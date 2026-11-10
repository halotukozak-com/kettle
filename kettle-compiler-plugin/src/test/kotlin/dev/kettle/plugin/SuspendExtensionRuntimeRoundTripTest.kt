package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.plugin.support.contextParametersFlagArgs
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real-pipeline checks that need the derivation but no Scala consumer: the derived facade forwarder descriptor
 * equals kotlinc's own host descriptor, and the value-class-receiver facade carries `plusOne` but never
 * `plusOneSuspend`. The consumer round trips of the same fixtures live in the `suspendext-*` plugin-derive
 * fixture folders.
 */
class SuspendExtensionRuntimeRoundTripTest {
    companion {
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
            @Language("kotlin") source: String = FIXTURE_SOURCE,
        ): KettleEmittedOutput = KettleEmittedClasspath.from(
            tmp,
            "SuspendExtension.kt" to source.trimIndent(),
            extraArgs = contextParametersFlagArgs(),
        )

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
                entry in kotlincHost!!,
                "expected kotlinc host to contain '$entry'; measured: $kotlincHost",
            )
        }

        val kettleFacade = members[$$"kettle/sample/SuspendExtension$package$"]
        assertTrue(kettleFacade != null, "expected the Kettle facade module class; classes were: ${members.keys}")
        expectedDescriptors.forEach { entry ->
            assertTrue(
                entry in kettleFacade!!,
                "expected the Kettle facade to contain '$entry'; measured: $kettleFacade",
            )
        }
    }

    /**
     * A table-stakes value-class receiver (Meters, no own type params, no interface) now erases the same
     * way a value-class-typed ordinary parameter/return does -- `plusOne` ships (its consumer round trip is the
     * `suspendext-value-class-receiver-*` fixture). `plusOneSuspend` still refuses, but through the pre-existing, unrelated
     * SUSPEND_VALUE_CLASS_COMPOUNDING guard: a suspend function's own compiled host is
     * name-mangled the same way whether the mangling comes from a parameter or a receiver, and the suspend
     * forwarder's exact host-name lookup cannot resolve either shape yet -- this was true before and stays
     * true after erasing the receiver, so it is not a new regression here.
     */
    @Test
    fun `value-class receiver -- the non-suspend twin now ships and round-trips, the suspend twin stays refused via SUSPEND-02`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, VALUE_CLASS_RECEIVER_FIXTURE_SOURCE)

        val facadeMembers = compiledMembers(out.classesDir)[$$"kettle/sample/SuspendExtension$package$"]
        assertTrue(
            facadeMembers != null && facadeMembers.any { it.startsWith("plusOne ") },
            "expected plusOne present in the derived facade; got: $facadeMembers",
        )
        assertTrue(
            facadeMembers != null && facadeMembers.none { it.startsWith("plusOneSuspend") },
            "expected plusOneSuspend entirely ABSENT from the derived facade; got: $facadeMembers",
        )
    }
}
