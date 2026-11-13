package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.shouldHaveMethod
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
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

    @Test
    fun `the patched Outer Inner class file has real accessor methods, and doubled reads through kotlinc's own getDoubled`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        out.kettleWarnings.shouldBeEmpty()

        val innerClassFile = out.classesDir.resolve($$"kettle/sample/Outer$Inner.class")
        withClue($$"expected a patched Outer$Inner.class, files were: $${out.files}") {
            Files.exists(innerClassFile).shouldBeTrue()
        }
        val innerBytes = Files.readAllBytes(innerClassFile)

        val innerFacts = ClassFileFacts.read(innerBytes)
        innerFacts.shouldHaveMethod("count", "()I")
        innerFacts.shouldHaveMethod("doubled", "()I")
        innerFacts.shouldHaveMethod("label", "()Ljava/lang/String;")
        innerFacts.shouldHaveMethod($$"label_$eq", "(Ljava/lang/String;)V")

        // doubled has no backing field (a computed property) -- its patched accessor must read through
        // kotlinc's OWN real compiled getDoubled(), not a nonexistent field.
        val doubledInvokes = invokesIn(innerBytes, "doubled", "()I")
        withClue(
            $$"expected doubled()I to INVOKEVIRTUAL kettle/sample/Outer$Inner.getDoubled()I; invokes were: $$doubledInvokes",
        ) {
            doubledInvokes.shouldExist {
                it.opcode == Opcodes.INVOKEVIRTUAL &&
                    it.owner == $$"kettle/sample/Outer$Inner" &&
                    it.name == "getDoubled" &&
                    it.descriptor == "()I"
            }
        }

        val groundTruthDir = Path.of("build/ground-truth/nested-plain-accessor")
        Files.createDirectories(groundTruthDir)
        Files.copy(
            innerClassFile,
            groundTruthDir.resolve($$"Outer$Inner.class"),
            java.nio.file.StandardCopyOption.REPLACE_EXISTING,
        )
    }
}
