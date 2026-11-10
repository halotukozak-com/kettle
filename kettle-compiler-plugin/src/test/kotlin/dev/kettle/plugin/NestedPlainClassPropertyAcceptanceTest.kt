package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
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
 * The patched `Outer$Inner` class file of a nested plain (non-`data`) Kotlin class carries real accessor
 * methods for its constructor `val`/`var` and a computed `val`. The Scala-on-a-real-JVM execution leg lives
 * in the `nestedprop-` plugin-derive fixture folder.
 */
class NestedPlainClassPropertyAcceptanceTest {
    companion {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            class Outer(val tag: String) {
                class Inner(val count: Int, var label: String) {
                    val doubled: Int get() = count * 2
                }
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Outer.kt" to FIXTURE_SOURCE.trimIndent())

    /** One method's own `MethodInsnNode`-shaped invocations, read without visiting a full `ClassNode`. */
    private data class Invoke(
        val opcode: Int,
        val owner: String,
        val name: String,
        val descriptor: String,
    )

    private fun invokesIn(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): List<Invoke> {
        val found = mutableListOf<Invoke>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name != methodName || descriptor != methodDescriptor) return null
                    return object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Int,
                            owner: String,
                            insnName: String,
                            insnDescriptor: String,
                            isInterface: Boolean,
                        ) {
                            found += Invoke(opcode, owner, insnName, insnDescriptor)
                        }
                    }
                }
            },
            ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    private fun hasMethod(
        classBytes: ByteArray,
        name: String,
        descriptor: String,
    ): Boolean {
        var found = false
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    methodName: String,
                    methodDescriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (methodName == name && methodDescriptor == descriptor) found = true
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    @Test
    fun `the patched Outer Inner class file has real accessor methods, and doubled reads through kotlinc's own getDoubled`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")

        val innerClassFile = out.classesDir.resolve($$"kettle/sample/Outer$Inner.class")
        assertTrue(Files.exists(innerClassFile), $$"expected a patched Outer$Inner.class, files were: $${out.files}")
        val innerBytes = Files.readAllBytes(innerClassFile)

        assertTrue(hasMethod(innerBytes, "count", "()I"), "expected a real count()I accessor")
        assertTrue(hasMethod(innerBytes, "doubled", "()I"), "expected a real doubled()I accessor")
        assertTrue(
            hasMethod(innerBytes, "label", "()Ljava/lang/String;"),
            "expected a real label()Ljava/lang/String; accessor",
        )
        assertTrue(
            hasMethod(innerBytes, $$"label_$eq", "(Ljava/lang/String;)V"),
            $$"expected a real label_$eq(String)V setter",
        )

        // doubled has no backing field (a computed property) -- its patched accessor must read through
        // kotlinc's OWN real compiled getDoubled(), not a nonexistent field.
        val doubledInvokes = invokesIn(innerBytes, "doubled", "()I")
        assertTrue(
            doubledInvokes.any {
                it.opcode == Opcodes.INVOKEVIRTUAL &&
                    it.owner == $$"kettle/sample/Outer$Inner" &&
                    it.name == "getDoubled" &&
                    it.descriptor == "()I"
            },
            $$"expected doubled()I to INVOKEVIRTUAL kettle/sample/Outer$Inner.getDoubled()I; invokes were: $$doubledInvokes",
        )

        val groundTruthDir = Path.of("build/ground-truth/nested-plain-accessor")
        Files.createDirectories(groundTruthDir)
        Files.copy(
            innerClassFile,
            groundTruthDir.resolve($$"Outer$Inner.class"),
            java.nio.file.StandardCopyOption.REPLACE_EXISTING,
        )
    }
}
