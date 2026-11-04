package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.plugin.support.contextParametersFlagArgs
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
    companion {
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

        val kettleRuntimeDerivedStdlibJars: List<Path> by lazy {
            (System.getProperty("kettle.runtime.derivedStdlibJar") ?: "")
                .split(java.io.File.pathSeparator)
                .filter { it.isNotBlank() }
                .map(Paths::get)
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
        // Meters is a table-stakes (non-generic, no interface) value-class receiver: it now erases the same
        // way a value-class-typed ORDINARY parameter/return does. plusOneSuspend still refuses, but via the
        // pre-existing, unrelated SUSPEND_VALUE_CLASS_COMPOUNDING guard (a suspend function's own compiled
        // host name-mangling is not yet resolvable by the suspend forwarder's exact-lookup, regardless of
        // whether the mangling comes from a parameter or a receiver).
        //language=kotlin
        const val VALUE_CLASS_RECEIVER_FIXTURE_SOURCE = """
            package kettle.sample

            @JvmInline
            value class Meters(val value: Double)

            fun Meters.plusOne(): Double = value + 1.0

            suspend fun Meters.plusOneSuspend(): Double = value + 1.0

            fun sanity(x: Int): Int = x
        """

        fun fixture(
            tmp: Path,
            @Language("kotlin") source: String = FIXTURE_SOURCE
        ): KettleEmittedOutput = KettleEmittedClasspath.from(
            tmp,
            "SuspendExtension.kt" to source.trimIndent(),
            extraArgs = contextParametersFlagArgs(),
        )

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
                extraClasspath = [classesDir, kotlinStdlibJar, kettleRuntimeJar],
                options = if (werror) ["-Werror"] else [],
            )
        }

        fun run(
            tmp: Path,
            name: String,
            @Language("Scala") source: String
        ): Any? {
            val out = fixture(tmp)
            assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
            assertTrue(
                out.attribution.runtimeBacking.skipped
                    .isEmpty(),
                "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
            )
            val compiled = compileConsumer(tmp, name, source, out.classesDir)
            assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
            return ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar) +
                    kettleRuntimeDerivedStdlibJars,
                "kettle.consumer.suspend.$name",
                "run",
            )
        }

        /** Reads back every `.class` file under [classesDir], keyed by internal class name -> "name descriptor" entries. */
        fun compiledMembers(classesDir: Path): Map<String, List<String>> = Files.walk(classesDir).use { paths ->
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
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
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
     * A table-stakes value-class receiver (Meters, no own type params, no interface) now erases the same
     * way a value-class-typed ordinary parameter/return does -- `plusOne` ships and round-trips on a real
     * JVM. `plusOneSuspend` still refuses, but through the pre-existing, unrelated
     * SUSPEND_VALUE_CLASS_COMPOUNDING guard (SUSPEND-02): a suspend function's own compiled host is
     * name-mangled the same way whether the mangling comes from a parameter or a receiver, and the suspend
     * forwarder's exact host-name lookup cannot resolve either shape yet -- this was true before and stays
     * true after erasing the receiver, so it is not a new regression here.
     */
    @Test
    fun `value-class receiver -- the non-suspend twin now ships and round-trips, the suspend twin stays refused via SUSPEND-02`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, VALUE_CLASS_RECEIVER_FIXTURE_SOURCE)

        val plusOneWarning = out.kettleWarnings.singleOrNull { it.contains("plusOne:") }
        val plusOneSuspendWarning = out.kettleWarnings.singleOrNull { it.contains("plusOneSuspend:") }
        assertTrue(
            plusOneWarning == null,
            "expected the non-suspend twin plusOne to ship, not be refused; got: ${out.kettleWarnings}",
        )
        assertTrue(
            plusOneSuspendWarning != null,
            "expected the suspend twin plusOneSuspend to stay refused; got: ${out.kettleWarnings}",
        )
        assertTrue(
            plusOneSuspendWarning!!.contains("SUSPEND-02"),
            "expected plusOneSuspend refused via the pre-existing suspend+value-class compounding guard, " +
                "not a value-class-receiver-specific one; got: '$plusOneSuspendWarning'",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skip -- plusOne resolves via the ordinary mangled-host forwarder, " +
                "plusOneSuspend is refused before emission ever runs; skips were: ${out.attribution.runtimeBacking.skipped}",
        )

        val facadeMembers = compiledMembers(out.classesDir)["kettle/sample/SuspendExtension\$package\$"]
        assertTrue(
            facadeMembers != null && facadeMembers.any { it.startsWith("plusOne ") },
            "expected plusOne present in the derived facade; got: $facadeMembers",
        )
        assertTrue(
            facadeMembers != null && facadeMembers.none { it.startsWith("plusOneSuspend") },
            "expected plusOneSuspend entirely ABSENT from the derived facade; got: $facadeMembers",
        )

        val compiled = compileConsumer(
            tmp,
            "ValueClassReceiver",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.plusOne

            object ValueClassReceiver:
              def run: Double = plusOne(5.0)()
            """.trimIndent(),
            out.classesDir,
        )
        assertTrue(compiled.success, "plusOne must resolve from Scala under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.suspend.ValueClassReceiver",
            "run",
        )
        assertEquals(6.0, result)

        val consumerMissingSuspend = compileConsumer(
            tmp,
            "MissingValueClassSuspendReceiver",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.plusOneSuspend

            object MissingValueClassSuspendReceiver:
              def run: String = "unreachable"
            """.trimIndent(),
            out.classesDir,
            werror = false,
        )
        assertTrue(
            !consumerMissingSuspend.success,
            "expected plusOneSuspend to be entirely absent from the derived facade (import must fail to " +
                "resolve):\n" + consumerMissingSuspend.output,
        )
    }
}
