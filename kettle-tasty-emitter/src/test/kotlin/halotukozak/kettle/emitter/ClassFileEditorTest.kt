package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import halotukozak.kettle.emitter.classfile.ClassFileEditor
import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.classfile.KettleClassFileWriter
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.shouldHaveInternalName
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.testkit.shouldHaveSuperName
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.removePrefix
import halotukozak.kettle.util.removeSuffix
import halotukozak.kettle.util.urlClassLoaderOfClasses
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Label
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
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
    ): Class<*> = loadAll(tmp, mapOf(internalName to bytes), internalName)

    private fun answerBody(value: Int): MethodVisitor.() -> Unit = {
        visitIntInsn(Opcode.BIPUSH, value)
        visitInsn(Opcode.IRETURN)
    }

    @Test
    fun `augmenting a class adds interfaces and methods and keeps the originals`() {
        val base = KettleClassFileWriter.emptyClass(JvmInternalName("kettle/fixture/Widget"))

        val augmented = ClassFileEditor.augment(base, addInterfaces = [JvmInternalName("java/io/Serializable")]) {
            method(NES("answer"), Descriptor("()I"), body = answerBody(42))
        }

        val facts = ClassFileFacts.read(augmented)
        facts shouldHaveInternalName JvmInternalName("kettle/fixture/Widget")
        facts shouldHaveSuperName JvmInternalName("java/lang/Object")
        facts.interfaces shouldContain JvmInternalName("java/io/Serializable")
        facts shouldHaveMethod ("answer" to "()I")
    }

    @Test
    fun `augment is idempotent by declared-member set`() {
        val base = KettleClassFileWriter.emptyClass(JvmInternalName("kettle/fixture/Widget"))
        var secondCallEmittedNew = true

        val once = ClassFileEditor.augment(base) {
            method(NES("answer"), Descriptor("()I"), body = answerBody(42))
        }
        val twice = ClassFileEditor.augment(once) {
            secondCallEmittedNew = method(NES("answer"), Descriptor("()I"), body = answerBody(42))
        }

        withClue("re-augmenting with the same member must not emit it again") { secondCallEmittedNew.shouldBeFalse() }
        ClassFileFacts.read(twice).methodSignatures shouldEqual ClassFileFacts.read(once).methodSignatures
    }

    @Test
    fun `a module class exposes a non-null MODULE dollar`(
        @TempDir tmp: Path,
    ) {
        val bytes = ClassFileEditor.moduleClass(JvmInternalName("kettle/fixture/Widget$"), []) {}

        val loaded = load(tmp, "kettle/fixture/Widget$", bytes)
        val moduleField = loaded.getField("MODULE$")
        moduleField.get(null).shouldNotBeNull()
    }

    /** Writes every entry of [classes] under [tmp], then loads [targetInternalName] through a single
     *  shared [URLClassLoader] -- lets a multi-class fixture (a real parent plus a real singleton plus
     *  the emitted facade) resolve each other by ordinary lazy classloading. */
    private fun loadAll(
        tmp: Path,
        classes: Map<String, ByteArray>,
        targetInternalName: String,
    ): Class<*> {
        val loader = urlClassLoaderOfClasses(tmp, classes, ClassLoader.getPlatformClassLoader())
        return Class.forName(targetInternalName.replace('/', '.'), true, loader)
    }

    /** `kettle/fixture/Base` -- real `java/lang/Object` parent with a real 2-arg-only `<init>`, mirroring
     *  `BiDiLensSpec`'s own real shape: a `describe()` reading both fields, and a public static
     *  `access$getN$p` bridge onto its own private `n` field, mirroring
     *  `BiDiLensSpec.access$getSet$p(BiDiLensSpec)` exactly (a parent-typed static bridge, callable with a
     *  subclass instance). `tag` is left package-visible rather than private, the simpler of the two
     *  options this plan allows, since `Host.getTag()` reads it directly. */
    private fun baseFixtureBytes(): ByteArray {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/fixture/Base"),
            null,
            JvmInternalName("java/lang/Object"),
        )
        writer.visitField(AccessFlag.FINAL, NES("tag"), Descriptor("Ljava/lang/String;"), null, null)
        writer.visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("n"), Descriptor("I"), null, null)

        val init = writer
            .visitMethod(
                AccessFlag.PUBLIC,
                NES("<init>"),
                Descriptor("(Ljava/lang/String;I)V"),
            ).shouldNotBeNull()
        init.visitCode()
        init.visitVarInsn(Opcode.ALOAD, 0)
        init.visitMethodInsn(
            Opcode.INVOKESPECIAL,
            JvmInternalName("java/lang/Object"),
            NES("<init>"),
            Descriptor("()V"),
            false,
        )
        init.visitVarInsn(Opcode.ALOAD, 0)
        init.visitVarInsn(Opcode.ALOAD, 1)
        init.visitFieldInsn(
            Opcode.PUTFIELD,
            JvmInternalName("kettle/fixture/Base"),
            NES("tag"),
            Descriptor("Ljava/lang/String;"),
        )
        init.visitVarInsn(Opcode.ALOAD, 0)
        init.visitVarInsn(Opcode.ILOAD, 2)
        init.visitFieldInsn(
            Opcode.PUTFIELD,
            JvmInternalName("kettle/fixture/Base"),
            NES("n"),
            Descriptor("I"),
        )
        init.visitInsn(Opcode.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val describe = writer
            .visitMethod(
                AccessFlag.PUBLIC or AccessFlag.FINAL,
                NES("describe"),
                Descriptor("()Ljava/lang/String;"),
            ).shouldNotBeNull()
        describe.visitCode()
        describe.visitTypeInsn(Opcode.NEW, JvmInternalName("java/lang/StringBuilder"))
        describe.visitInsn(Opcode.DUP)
        describe.visitMethodInsn(
            Opcode.INVOKESPECIAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("<init>"),
            Descriptor("()V"),
            false,
        )
        describe.visitVarInsn(Opcode.ALOAD, 0)
        describe.visitFieldInsn(
            Opcode.GETFIELD,
            JvmInternalName("kettle/fixture/Base"),
            NES("tag"),
            Descriptor("Ljava/lang/String;"),
        )
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("append"),
            Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
            false,
        )
        describe.visitLdcInsn("/")
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("append"),
            Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
            false,
        )
        describe.visitVarInsn(Opcode.ALOAD, 0)
        describe.visitFieldInsn(
            Opcode.GETFIELD,
            JvmInternalName("kettle/fixture/Base"),
            NES("n"),
            Descriptor("I"),
        )
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("append"),
            Descriptor("(I)Ljava/lang/StringBuilder;"),
            false,
        )
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("toString"),
            Descriptor("()Ljava/lang/String;"),
            false,
        )
        describe.visitInsn(Opcode.ARETURN)
        describe.visitMaxs(0, 0)
        describe.visitEnd()

        val accessor = writer
            .visitMethod(
                AccessFlag.PUBLIC or AccessFlag.STATIC,
                NES($$"access$getN$p"),
                Descriptor("(Lkettle/fixture/Base;)I"),
            ).shouldNotBeNull()
        accessor.visitCode()
        accessor.visitVarInsn(Opcode.ALOAD, 0)
        accessor.visitFieldInsn(
            Opcode.GETFIELD,
            JvmInternalName("kettle/fixture/Base"),
            NES("n"),
            Descriptor("I"),
        )
        accessor.visitInsn(Opcode.IRETURN)
        accessor.visitMaxs(0, 0)
        accessor.visitEnd()

        writer.visitEnd()
        return writer.toByteArray()
    }

    /** `kettle/fixture/PrivBase` -- mirrors `BiDiPathLensSpec`'s real shape: a package-visible `tag` field
     *  plus a PRIVATE `sink` field with NO getter and NO `access$` bridge -- the exact zero-accessible-
     *  candidate shape [ClassFileEditor.SuperCtorArg.HostPrivateField] exists to read around. */
    private fun privBaseFixtureBytes(): ByteArray {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC,
            JvmInternalName("kettle/fixture/PrivBase"),
            null,
            JvmInternalName("java/lang/Object"),
        )
        writer.visitField(AccessFlag.FINAL, NES("tag"), Descriptor("Ljava/lang/String;"), null, null)
        writer.visitField(
            AccessFlag.PRIVATE or AccessFlag.FINAL,
            NES("sink"),
            Descriptor("Ljava/util/List;"),
            null,
            null,
        )

        val init = writer
            .visitMethod(
                AccessFlag.PUBLIC,
                NES("<init>"),
                Descriptor("(Ljava/lang/String;Ljava/util/List;)V"),
            ).shouldNotBeNull()
        init.visitCode()
        init.visitVarInsn(Opcode.ALOAD, 0)
        init.visitMethodInsn(
            Opcode.INVOKESPECIAL,
            JvmInternalName("java/lang/Object"),
            NES("<init>"),
            Descriptor("()V"),
            false,
        )
        init.visitVarInsn(Opcode.ALOAD, 0)
        init.visitVarInsn(Opcode.ALOAD, 1)
        init.visitFieldInsn(
            Opcode.PUTFIELD,
            JvmInternalName("kettle/fixture/PrivBase"),
            NES("tag"),
            Descriptor("Ljava/lang/String;"),
        )
        init.visitVarInsn(Opcode.ALOAD, 0)
        init.visitVarInsn(Opcode.ALOAD, 2)
        init.visitFieldInsn(
            Opcode.PUTFIELD,
            JvmInternalName("kettle/fixture/PrivBase"),
            NES("sink"),
            Descriptor("Ljava/util/List;"),
        )
        init.visitInsn(Opcode.RETURN)
        init.visitMaxs(0, 0)
        init.visitEnd()

        val describe = writer
            .visitMethod(
                AccessFlag.PUBLIC or AccessFlag.FINAL,
                NES("describe"),
                Descriptor("()Ljava/lang/String;"),
            ).shouldNotBeNull()
        describe.visitCode()
        describe.visitTypeInsn(Opcode.NEW, JvmInternalName("java/lang/StringBuilder"))
        describe.visitInsn(Opcode.DUP)
        describe.visitMethodInsn(
            Opcode.INVOKESPECIAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("<init>"),
            Descriptor("()V"),
            false,
        )
        describe.visitVarInsn(Opcode.ALOAD, 0)
        describe.visitFieldInsn(
            Opcode.GETFIELD,
            JvmInternalName("kettle/fixture/PrivBase"),
            NES("tag"),
            Descriptor("Ljava/lang/String;"),
        )
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("append"),
            Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
            false,
        )
        describe.visitLdcInsn("/")
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("append"),
            Descriptor("(Ljava/lang/String;)Ljava/lang/StringBuilder;"),
            false,
        )
        describe.visitVarInsn(Opcode.ALOAD, 0)
        describe.visitFieldInsn(
            Opcode.GETFIELD,
            JvmInternalName("kettle/fixture/PrivBase"),
            NES("sink"),
            Descriptor("Ljava/util/List;"),
        )
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("append"),
            Descriptor("(Ljava/lang/Object;)Ljava/lang/StringBuilder;"),
            false,
        )
        describe.visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmInternalName("java/lang/StringBuilder"),
            NES("toString"),
            Descriptor("()Ljava/lang/String;"),
            false,
        )
        describe.visitInsn(Opcode.ARETURN)
        describe.visitMaxs(0, 0)
        describe.visitEnd()

        writer.visitEnd()
        return writer.toByteArray()
    }

    @Test
    fun `a branching method body verifies and executes`(
        @TempDir tmp: Path,
    ) {
        val base = KettleClassFileWriter.emptyClass(JvmInternalName("kettle/fixture/Picker"))
        val augmented = ClassFileEditor.augment(base) {
            method(
                NES("pick"),
                Descriptor("(I)Ljava/lang/String;"),
                access = AccessFlag.PUBLIC or AccessFlag.STATIC,
            ) {
                visitVarInsn(Opcode.ILOAD, 0)
                val labelA = Label()
                val labelB = Label()
                val labelDefault = Label()
                visitTableSwitchInsn(0, 1, labelDefault, labelA, labelB)
                visitLabel(labelA)
                visitLdcInsn("a")
                visitInsn(Opcode.ARETURN)
                visitLabel(labelB)
                visitLdcInsn("b")
                visitInsn(Opcode.ARETURN)
                visitLabel(labelDefault)
                visitTypeInsn(Opcode.NEW, JvmInternalName("java/lang/IndexOutOfBoundsException"))
                visitInsn(Opcode.DUP)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/IndexOutOfBoundsException"),
                    NES("<init>"),
                    Descriptor("()V"),
                    false,
                )
                visitInsn(Opcode.ATHROW)
            }
        }

        val loaded = load(tmp, "kettle/fixture/Picker", augmented)
        val pick = loaded.getMethod("pick", Int::class.javaPrimitiveType)

        pick.invoke(null, 0) shouldEqual "a"
        pick.invoke(null, 1) shouldEqual "b"
        val ex = shouldThrow<InvocationTargetException> { pick.invoke(null, 7) }
        ex.cause.shouldBeInstanceOf<IndexOutOfBoundsException>()
    }

    @Test
    fun `an augmented class still accepts TASTY attributes`() {
        val base = KettleClassFileWriter.emptyClass(JvmInternalName("kettle/fixture/Widget"))
        val augmented = ClassFileEditor.augment(base) {
            method(NES("answer"), Descriptor("()I"), body = answerBody(42))
        }

        val attributed = CompanionClassWriter.addTastyAttributes(augmented, ByteArray(16))

        val facts = ClassFileFacts.read(attributed)
        facts shouldHaveMethod ("answer" to "()I")
    }
}
