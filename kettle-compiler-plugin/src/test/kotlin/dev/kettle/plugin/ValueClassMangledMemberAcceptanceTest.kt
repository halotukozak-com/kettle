package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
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
 * Real-JVM acceptance evidence for the fourth measured shape (VALCLASS-13, Phase 84-02): a non-suspend
 * member function of an ORDINARY (non-value-class) class taking a value-class parameter --
 * `RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE`. `lengthPlusOne` is parameter-only erasure; `scaled` mixes
 * an erased value-class parameter, a plain `Int` parameter, and an erased value-class return; `plain` is
 * the unmangled control.
 */
class ValueClassMangledMemberAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val RULER_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val value: Double)

            class Ruler {
                fun lengthPlusOne(x: Meters): Double = x.value + 1.0
                fun scaled(x: Meters, k: Int): Meters = Meters(x.value * k)
                fun plain(n: Int): Int = n + 1
            }
            """
    }

    /** Collects a class's own declared method name+descriptor pairs, code/debug/frames skipped. */
    private fun methodSignatures(bytes: ByteArray): Set<String> {
        val names = mutableSetOf<String>()
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    names += "$name$descriptor"
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return names
    }

    @Test
    fun `a real Scala 3 consumer calls a value-class-erased ordinary-class member and gets the real result`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ruler.kt" to RULER_FIXTURE.trimIndent())
        assertTrue(out.kettleWarnings.isEmpty(), "Ruler must derive with zero diagnostics; got:\n${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.none { "kettle/sample/Ruler" in it },
            "every Ruler member forwarder must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcmember

                    object Consumer:
                      def one: Double = new kettle.sample.Ruler().lengthPlusOne(3.0)
                      def two: Double = new kettle.sample.Ruler().scaled(2.5, 2)
                      def ctl: Int = new kettle.sample.Ruler().plain(4)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(
            compiled.success,
            "Ruler's value-class-erased member forwarders must compile under -Werror:\n" + compiled.output,
        )

        val classpath = listOf(consumerOut, out.classesDir, kotlinStdlibJar)
        val one = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.vcmember.Consumer", "one")
        val two = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.vcmember.Consumer", "two")
        val ctl = ScalaOracle.invokeObjectMethod(classpath, "kettle.consumer.vcmember.Consumer", "ctl")
        assertEquals(4.0, one)
        assertEquals(5.0, two)
        assertEquals(5, ctl)
    }

    @Test
    fun `the patched Ruler class carries both the real mangled method and the new plain-named forwarder`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ruler.kt" to RULER_FIXTURE.trimIndent())
        val signatures = methodSignatures(Files.readAllBytes(out.classesDir.resolve("kettle/sample/Ruler.class")))

        assertTrue(
            signatures.any { it.startsWith("lengthPlusOne-") && it.endsWith("(D)D") },
            "expected a real, untouched kotlinc-mangled lengthPlusOne-<hash>(D)D; got: ${signatures.sorted()}",
        )
        assertTrue(
            signatures.contains("lengthPlusOne(D)D"),
            "expected the new patched plain-named forwarder lengthPlusOne(D)D; got: ${signatures.sorted()}",
        )
        assertTrue(
            signatures.none { it.startsWith("plain-") },
            "plain has no value-class erasure and must get no mangled sibling; got: ${signatures.sorted()}",
        )
        assertEquals(
            1,
            signatures.count { it == "plain(I)I" },
            "plain(I)I must stay the single, real, unpatched control method; got: ${signatures.sorted()}",
        )
    }
}
