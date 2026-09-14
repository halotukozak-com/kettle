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
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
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

    private fun answerBody(value: Int): MethodVisitor.() -> Unit = {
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

    /** A sealed parent's class bytes with [permitted] as its `PermittedSubclasses` (JEP 409). */
    private fun sealedParentBytes(internalName: String, permitted: List<String>): ByteArray {
        val writer = ClassWriter(0)
        writer.visit(
            Opcodes.V17,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
            internalName,
            null,
            "java/lang/Object",
            null,
        )
        permitted.forEach { writer.visitPermittedSubclass(it) }
        writer.visitEnd()
        return writer.toByteArray()
    }

    /** Reads back a class's own `PermittedSubclasses` entries, in declaration order. */
    private fun permittedSubclassesOf(classBytes: ByteArray): List<String> {
        val found = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitPermittedSubclass(permittedSubclass: String) {
                    found += permittedSubclass
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    @Test
    fun `addPermittedSubclass appends to an existing PermittedSubclasses attribute`() {
        val parent = sealedParentBytes("kettle/fixture/Toggle", listOf("kettle/fixture/On"))

        val patch = ClassFileEditor.addPermittedSubclass(parent, "kettle/fixture/Off\$")

        assertTrue(patch is ClassFileEditor.PermittedSubclassPatch.Patched, "expected Patched, got $patch")
        val patched = (patch as ClassFileEditor.PermittedSubclassPatch.Patched).classBytes
        assertEquals(listOf("kettle/fixture/On", "kettle/fixture/Off\$"), permittedSubclassesOf(patched))
    }

    @Test
    fun `addPermittedSubclass is a no-op when the name is already listed`() {
        val parent = sealedParentBytes("kettle/fixture/Toggle", listOf("kettle/fixture/On", "kettle/fixture/Off\$"))

        val patch = ClassFileEditor.addPermittedSubclass(parent, "kettle/fixture/Off\$")

        assertEquals(ClassFileEditor.PermittedSubclassPatch.AlreadyListed, patch)
    }

    @Test
    fun `addPermittedSubclass does nothing when the parent has no PermittedSubclasses attribute at all`() {
        val plain = KettleClassFileWriter.emptyClass("kettle/fixture/Toggle")

        val patch = ClassFileEditor.addPermittedSubclass(plain, "kettle/fixture/Off\$")

        assertEquals(ClassFileEditor.PermittedSubclassPatch.NoAttribute, patch)
    }
}
