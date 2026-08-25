package dev.kettle.emitter

import dev.kettle.emitter.classfile.ClassFileEditor
import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.classfile.KettleClassFileWriter
import dev.kettle.testkit.ClassFileFacts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * Pins [ClassFileEditor] — the only file in Kettle allowed to import `org.objectweb.asm` — proving it
 * produces bytecode that a real JVM loads, verifies, and executes, including a branching method (the
 * `COMPUTE_FRAMES` proof) and a module class with a working `MODULE$`.
 */
class ClassFileEditorTest {
    private fun load(
        tmp: Path,
        internalName: String,
        bytes: ByteArray,
    ): Class<*> {
        val classFile = tmp.resolve("$internalName.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, bytes)
        val loader = URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())
        return Class.forName(internalName.replace('/', '.'), true, loader)
    }

    private fun answerBody(value: Int): MethodVisitor.() -> Unit =
        {
            visitIntInsn(Opcodes.BIPUSH, value)
            visitInsn(Opcodes.IRETURN)
        }

    @Test
    fun `augmenting a class adds interfaces and methods and keeps the originals`() {
        val base = KettleClassFileWriter.emptyClass("kettle/fixture/Widget")

        val augmented =
            ClassFileEditor.augment(base, addInterfaces = listOf("java/io/Serializable")) {
                method("answer", "()I", body = answerBody(42))
            }

        val facts = ClassFileFacts.read(augmented)
        assertEquals("kettle/fixture/Widget", facts.internalName)
        assertEquals("java/lang/Object", facts.superName)
        assertTrue(facts.interfaces.contains("java/io/Serializable"))
        assertTrue(facts.hasMethod("answer", "()I"))
    }

    @Test
    fun `augment is idempotent by declared-member set`() {
        val base = KettleClassFileWriter.emptyClass("kettle/fixture/Widget")
        var secondCallEmittedNew = true

        val once =
            ClassFileEditor.augment(base) {
                method("answer", "()I", body = answerBody(42))
            }
        val twice =
            ClassFileEditor.augment(once) {
                secondCallEmittedNew = method("answer", "()I", body = answerBody(42))
            }

        assertFalse(secondCallEmittedNew, "re-augmenting with the same member must not emit it again")
        assertEquals(ClassFileFacts.read(once).methodSignatures, ClassFileFacts.read(twice).methodSignatures)
    }

    @Test
    fun `a module class exposes a non-null MODULE dollar`(
        @TempDir tmp: Path,
    ) {
        val bytes = ClassFileEditor.moduleClass("kettle/fixture/Widget\$", emptyList()) {}

        val loaded = load(tmp, "kettle/fixture/Widget\$", bytes)
        val moduleField = loaded.getField("MODULE\$")
        assertNotNull(moduleField.get(null))
    }

    @Test
    fun `a branching method body verifies and executes`(
        @TempDir tmp: Path,
    ) {
        val base = KettleClassFileWriter.emptyClass("kettle/fixture/Picker")
        val augmented =
            ClassFileEditor.augment(base) {
                method(
                    "pick",
                    "(I)Ljava/lang/String;",
                    access = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                ) {
                    visitVarInsn(Opcodes.ILOAD, 0)
                    val labelA = Label()
                    val labelB = Label()
                    val labelDefault = Label()
                    visitTableSwitchInsn(0, 1, labelDefault, labelA, labelB)
                    visitLabel(labelA)
                    visitLdcInsn("a")
                    visitInsn(Opcodes.ARETURN)
                    visitLabel(labelB)
                    visitLdcInsn("b")
                    visitInsn(Opcodes.ARETURN)
                    visitLabel(labelDefault)
                    visitTypeInsn(Opcodes.NEW, "java/lang/IndexOutOfBoundsException")
                    visitInsn(Opcodes.DUP)
                    visitMethodInsn(
                        Opcodes.INVOKESPECIAL,
                        "java/lang/IndexOutOfBoundsException",
                        "<init>",
                        "()V",
                        false,
                    )
                    visitInsn(Opcodes.ATHROW)
                }
            }

        val loaded = load(tmp, "kettle/fixture/Picker", augmented)
        val pick = loaded.getMethod("pick", Int::class.javaPrimitiveType)

        assertEquals("a", pick.invoke(null, 0))
        assertEquals("b", pick.invoke(null, 1))
        val ex = assertThrows(InvocationTargetException::class.java) { pick.invoke(null, 7) }
        assertTrue(ex.cause is IndexOutOfBoundsException, "cause was ${ex.cause}")
    }

    @Test
    fun `an augmented class still accepts TASTY attributes`() {
        val base = KettleClassFileWriter.emptyClass("kettle/fixture/Widget")
        val augmented =
            ClassFileEditor.augment(base) {
                method("answer", "()I", body = answerBody(42))
            }

        val attributed = CompanionClassWriter.addTastyAttributes(augmented, ByteArray(16))

        val facts = ClassFileFacts.read(attributed)
        assertTrue(facts.hasMethod("answer", "()I"))
    }
}
