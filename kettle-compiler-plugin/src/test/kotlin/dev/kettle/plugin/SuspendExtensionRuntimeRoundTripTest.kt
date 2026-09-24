package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Proves SUSPEND-03 by real composition: a Kotlin `suspend` extension function goes through the full real
 * pipeline (real kotlinc -> Kettle plugin -> real scalac -> real JVM), the derived facade's descriptor is
 * byte-identical to kotlinc's own host descriptor (SC1), and it executes correctly on a real JVM on both
 * CPS outcomes -- did-not-suspend and did-suspend-and-resumed (SC2).
 */
class SuspendExtensionRuntimeRoundTripTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        val kettleRuntimeJar: Path by lazy {
            Paths.get(
                Class
                    .forName("dev.kettle.runtime.FutureContinuation")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            import java.util.concurrent.CountDownLatch
            import kotlin.coroutines.resume
            import kotlin.coroutines.suspendCoroutine

            interface Logger { fun log(msg: String) }

            class Gate {
                private val latch = CountDownLatch(1)
                fun open() { latch.countDown() }
                fun awaitOpen() { latch.await() }
            }

            suspend fun Int.doubledSuspend(): Int = this * 2

            suspend fun String.greetSuspend(greeting: String): String = greeting + ", " + this

            context(logger: Logger)
            suspend fun String.shoutSuspend(): String {
                logger.log("shout " + this)
                return uppercase() + "!"
            }

            suspend fun Int.doubledLater(gate: Gate): Int = suspendCoroutine { cont ->
                Thread({ gate.awaitOpen(); cont.resume(this * 2) }, "kettle-resumer").start()
            }

            suspend fun String.echoLater(gate: Gate, suffix: String): String = suspendCoroutine { cont ->
                Thread({ gate.awaitOpen(); cont.resume(this + suffix + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
            }
        """

        // Separate fixture, NOT merged into FIXTURE_SOURCE above (which must keep asserting zero warnings).
        // Measures the one receiver-side compounding edge the mapper source reveals: `receiverParam` is built
        // from `receiver.type.toScala3()` with no value-class erasure, unlike ordinary parameter/return
        // positions.
        //language=kotlin
        const val VALUE_CLASS_RECEIVER_FIXTURE_SOURCE = """
            package kettle.sample

            @JvmInline
            value class Meters(val value: Double)

            fun Meters.plusOne(): Double = value + 1.0

            suspend fun Meters.plusOneSuspend(): Double = value + 1.0

            fun sanity(x: Int): Int = x
        """

        fun fixture(tmp: Path, @Language("kotlin") source: String = FIXTURE_SOURCE): KettleEmittedOutput =
            KettleEmittedClasspath.from(tmp, "SuspendExtension.kt" to source.trimIndent())

        fun compileConsumer(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
            classesDir: Path,
            werror: Boolean = true,
        ): ScalaCompileResult {
            val consumerOut = Files.createDirectories(tmp.resolve(name))
            return ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(classesDir, kotlinStdlibJar, kettleRuntimeJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )
        }

        fun run(tmp: Path, name: String, @Language("Scala") source: String): Any? {
            val out = fixture(tmp)
            assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
            assertTrue(
                out.attribution.runtimeBacking.skipped.isEmpty(),
                "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
            )
            val compiled = compileConsumer(tmp, name, source, out.classesDir)
            assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
            return ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar),
                "kettle.consumer.suspend.$name",
                "run",
            )
        }

        /** Reads back every `.class` file under [classesDir], keyed by internal class name -> "name descriptor" entries. */
        fun compiledMembers(classesDir: Path): Map<String, List<String>> =
            Files.walk(classesDir).use { paths ->
                paths
                    .filter { it.toString().endsWith(".class") }
                    .toList()
                    .associate { classFile ->
                        var internalName = ""
                        val methods = mutableListOf<String>()
                        ClassReader(Files.readAllBytes(classFile)).accept(
                            object : ClassVisitor(Opcodes.ASM9) {
                                override fun visit(
                                    version: Int,
                                    access: Int,
                                    name: String,
                                    signature: String?,
                                    superName: String?,
                                    interfaces: Array<out String>?,
                                ) {
                                    internalName = name
                                }

                                override fun visitMethod(
                                    access: Int,
                                    name: String,
                                    descriptor: String,
                                    signature: String?,
                                    exceptions: Array<out String>?,
                                ): MethodVisitor? {
                                    methods += "$name $descriptor"
                                    return null
                                }
                            },
                            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                        )
                        internalName to methods
                    }
            }
    }

    @Test
    fun `SC1 -- the Kettle facade forwarder descriptor equals kotlinc's own host descriptor, receiver leading, continuation trailing`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        val members = compiledMembers(out.classesDir)

        val expectedDescriptors = listOf(
            "doubledSuspend (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "greetSuspend (Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "shoutSuspend (Lkettle/sample/Logger;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "doubledLater (ILkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "echoLater (Ljava/lang/String;Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        )

        val kotlincHost = members["kettle/sample/SuspendExtensionKt"]
        assertTrue(kotlincHost != null, "expected kotlinc's own host class; classes were: ${members.keys}")
        expectedDescriptors.forEach { entry ->
            assertTrue(
                kotlincHost!!.contains(entry),
                "expected kotlinc host to contain '$entry'; measured: $kotlincHost",
            )
        }

        val kettleFacade = members["kettle/sample/SuspendExtension\$package\$"]
        assertTrue(kettleFacade != null, "expected the Kettle facade module class; classes were: ${members.keys}")
        expectedDescriptors.forEach { entry ->
            assertTrue(
                kettleFacade!!.contains(entry),
                "expected the Kettle facade to contain '$entry'; measured: $kettleFacade",
            )
        }
    }

    @Test
    fun `SC2 did-not-suspend -- arity-0 suspend extension returns 42 and the Future is already complete`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "DoubledSuspend",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.doubledSuspend
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object DoubledSuspend:
              def run: String =
                val f = Future.fromSuspend(21.doubledSuspend())
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, Duration.Inf)}"
            """.trimIndent(),
        )
        assertEquals("true:42", result)
    }

    @Test
    fun `SC2 did-not-suspend -- suspend extension with own params composes receiver and ordinary clause`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "GreetSuspend",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.greetSuspend
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object GreetSuspend:
              def run: String =
                val f = Future.fromSuspend("bob".greetSuspend("hello"))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, Duration.Inf)}"
            """.trimIndent(),
        )
        assertEquals("true:hello, bob", result)
    }

    @Test
    fun `SC2 did-not-suspend -- context param, receiver and trailing continuation all on one function`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ShoutSuspend",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.{Logger, shoutSuspend}
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ShoutSuspend:
              def run: String =
                given Logger = new Logger { def log(msg: String): Unit = () }
                val f = Future.fromSuspend("bob".shoutSuspend())
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, Duration.Inf)}"
            """.trimIndent(),
        )
        assertEquals("true:BOB!", result)
    }

    @Test
    fun `SC2 did-suspend-and-resumed -- a primitive-returning suspend extension genuinely suspends and resumes on another thread`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "DoubledLater",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.{Gate, doubledLater}
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object DoubledLater:
              def run: String =
                val gate = new Gate()
                val f = Future.fromSuspend(21.doubledLater(gate))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("false:42", result)
    }

    @Test
    fun `SC2 did-suspend-and-resumed -- a reference-returning suspend extension with own params resumes with the real value`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "EchoLater",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.{Gate, echoLater}
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object EchoLater:
              def run: String =
                val gate = new Gate()
                val f = Future.fromSuspend("hi".echoLater(gate, "!"))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("false:hi!@kettle-resumer", result)
    }

    /**
     * Value-class-receiver measurement, MEASURED FIRST with no `src/main` change (see this class's own test
     * report for the raw facts): `fun Meters.plusOne()` and `suspend fun Meters.plusOneSuspend()` are refused
     * IDENTICALLY, before either the suspend check or emission ever runs. `receiverParam`'s own
     * `Scala3TypeMapping.unrepresentableReason(receiver.type)` call (lines 1209-1217) refuses EVERY value-class
     * receiver unconditionally -- `ref.isValueClass -> "... is a @JvmInline value class ..."` -- with no
     * suspend-aware branch reachable afterwards. Real, quoted warnings from this fixture:
     *
     * ```
     * w: Kettle: extension function SuspendExtension.plusOne: kettle.sample.Meters is a @JvmInline value
     * class; its real compiled ABI (a private/synthetic constructor, parameter-position name mangling) is
     * not representable [at SuspendExtension.kt:6] [@JvmInline value class; tracked as FUTURE-05]
     * w: Kettle: extension function SuspendExtension.plusOneSuspend: kettle.sample.Meters is a @JvmInline
     * value class; its real compiled ABI (a private/synthetic constructor, parameter-position name mangling)
     * is not representable [at SuspendExtension.kt:8] [@JvmInline value class; tracked as FUTURE-05]
     * ```
     *
     * Both are tracked as **FUTURE-05** (a pre-existing value-class-receiver gap), never SUSPEND-02/03 --
     * this is outcome C: a PRE-EXISTING extension+value-class limit, not a SUSPEND-03 regression. kotlinc's
     * own host class (`SuspendExtensionKt`) compiles both real, mangled host methods fine
     * (`plusOne-WBzxQrk (D)D`, `plusOneSuspend-t0GqYWM (DLkotlin/coroutines/Continuation;)Ljava/lang/Object;`)
     * -- only the Kettle facade omits them, both refused up front at the mapper level (never a runtime-backing
     * skip, `out.attribution.runtimeBacking.skipped` is empty for both, never a crash, never a silently broken
     * signature). Not fixed in this phase -- see this plan's own `52-02-SUMMARY.md` for the deferred-followup
     * flag.
     */
    @Test
    fun `value-class receiver -- both the non-suspend and suspend twin are refused identically, a pre-existing FUTURE-05 limit, not SUSPEND-03`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, VALUE_CLASS_RECEIVER_FIXTURE_SOURCE)

        val plusOneWarning = out.kettleWarnings.singleOrNull { it.contains("plusOne:") }
        val plusOneSuspendWarning = out.kettleWarnings.singleOrNull { it.contains("plusOneSuspend:") }
        assertTrue(
            plusOneWarning != null,
            "expected the non-suspend twin plusOne to be refused with a located warning; got: ${out.kettleWarnings}",
        )
        assertTrue(
            plusOneSuspendWarning != null,
            "expected the suspend twin plusOneSuspend to be refused with a located warning; got: ${out.kettleWarnings}",
        )
        assertTrue(
            plusOneWarning!!.contains("FUTURE-05") && plusOneSuspendWarning!!.contains("FUTURE-05"),
            "expected BOTH refusals tracked as the pre-existing FUTURE-05 value-class-receiver gap (never " +
                "SUSPEND-02/03 -- this is not a suspend-specific regression); got: " +
                "plusOne='$plusOneWarning', plusOneSuspend='$plusOneSuspendWarning'",
        )
        assertTrue(
            plusOneWarning.contains("@JvmInline value class") && plusOneSuspendWarning!!.contains("@JvmInline value class"),
            "expected both refusals to name the SAME root cause (a @JvmInline value class receiver, not a " +
                "suspend-specific one); got: plusOne='$plusOneWarning', plusOneSuspend='$plusOneSuspendWarning'",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected NO runtime-backing skip for either function -- both refused up front at the mapper " +
                "level, never emitted with a broken forwarder; skips were: ${out.attribution.runtimeBacking.skipped}",
        )

        val facadeMembers = compiledMembers(out.classesDir)["kettle/sample/SuspendExtension\$package\$"]
        assertTrue(
            facadeMembers != null && facadeMembers.none { it.startsWith("plusOne") },
            "expected plusOne/plusOneSuspend entirely ABSENT from the derived facade; got: $facadeMembers",
        )

        val compiled = compileConsumer(
            tmp,
            "MissingValueClassReceiver",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.{plusOne, plusOneSuspend}

            object MissingValueClassReceiver:
              def run: String = "unreachable"
            """.trimIndent(),
            out.classesDir,
            werror = false,
        )
        assertTrue(
            !compiled.success,
            "expected plusOne/plusOneSuspend to be entirely absent from the derived facade (import must fail " +
                "to resolve):\n" + compiled.output,
        )
    }
}
