package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real-JVM acceptance evidence for a non-suspend member function of an ORDINARY (non-value-class) class
 * taking a value-class parameter --
 * `RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE`. `lengthPlusOne` is parameter-only erasure; `scaled` mixes
 * an erased value-class parameter, a plain `Int` parameter, and an erased value-class return; `plain` is
 * the unmangled control.
 */
class ValueClassMangledMemberAcceptanceTest {
    companion {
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
    fun `the patched Ruler class carries both the real mangled method and the new plain-named forwarder`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ruler.kt" to RULER_FIXTURE.trimIndent())
        val signatures = methodSignatures(Files.readAllBytes(out.classesDir.resolve("kettle/sample/Ruler.class")))

        withClue("expected a real, untouched kotlinc-mangled lengthPlusOne-<hash>(D)D") {
            signatures.shouldExist { it.startsWith("lengthPlusOne-") && it.endsWith("(D)D") }
        }
        withClue("expected the new patched plain-named forwarder lengthPlusOne(D)D") {
            signatures.shouldContain("lengthPlusOne(D)D")
        }
        withClue("plain has no value-class erasure and must get no mangled sibling") {
            signatures.filter { it.startsWith("plain-") }.shouldBeEmpty()
        }
        assertEquals(
            1,
            signatures.count { it == "plain(I)I" },
            "plain(I)I must stay the single, real, unpatched control method; got: ${signatures.sorted()}",
        )
    }
}
