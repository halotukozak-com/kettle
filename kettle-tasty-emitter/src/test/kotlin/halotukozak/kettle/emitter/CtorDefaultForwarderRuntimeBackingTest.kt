package halotukozak.kettle.emitter

// Constructor default ABI: marker-mask

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.CtorDefaultForwarderRuntimeBacking
import halotukozak.kettle.emitter.classfile.CtorDefaultForwarderRuntimeBacking.emitApplyBody
import halotukozak.kettle.emitter.classfile.CtorDefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * ASM-level proof for [CtorDefaultForwarderRuntimeBacking.emitBody]: every dropped
 * constructor parameter's dummy is interleaved at its ORIGINAL declaration position, driven by
 * [RuntimeBackingSpec.CtorDefaultForwarder.mask] + the real marker+mask `<init>` descriptor, local slots
 * advance by the real JVM argument size, and the final invoke is `INVOKESPECIAL` into kotlinc's own real
 * second `<init>` (never `INVOKESTATIC` -- a JVM `<init>` can never be `INVOKESTATIC`d, so no `<init>$default`
 * static method ever exists). Mirrors [DefaultForwarderRuntimeBackingTest]'s own instruction-list idiom.
 */
class CtorDefaultForwarderRuntimeBackingTest {
    /** Records the exact instruction stream [CtorDefaultForwarderRuntimeBacking.emitBody] writes, as printable strings. */
    private class Recorder : MethodVisitor(APIVersion.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
            insns += "${opcodeName(opcode.underlying)} $varIndex"
        }

        override fun visitInsn(opcode: Opcode) {
            insns += opcodeName(opcode.underlying)
        }

        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) {
            insns += "${opcodeName(opcode.underlying)} $typeName"
        }

        override fun visitLdcInsn(value: Any?) {
            insns += "LDC $value"
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            insns += opcodeName(opcode.underlying)
        }
    }

    private fun emit(
        forwarder: RuntimeBackingSpec.CtorDefaultForwarder,
        rootInternalName: JvmInternalName = JvmInternalName("kettle/sample/Sized"),
    ): List<String> = with(Recorder()) {
        emitBody(forwarder, rootInternalName)
        insns
    }

    companion {
        private fun opcodeName(op: Int): String = when (op) {
            Opcodes.ALOAD -> "ALOAD"
            Opcodes.ILOAD -> "ILOAD"
            Opcodes.LLOAD -> "LLOAD"
            Opcodes.ICONST_0 -> "ICONST_0"
            Opcodes.LCONST_0 -> "LCONST_0"
            Opcodes.FCONST_0 -> "FCONST_0"
            Opcodes.DCONST_0 -> "DCONST_0"
            Opcodes.ACONST_NULL -> "ACONST_NULL"
            Opcodes.INVOKESPECIAL -> "INVOKESPECIAL"
            Opcodes.RETURN -> "RETURN"
            Opcodes.ARETURN -> "ARETURN"
            Opcodes.NEW -> "NEW"
            Opcodes.DUP -> "DUP"
            else -> "OP_$op"
        }

        /** A minimal, real ASM-built class declaring only the FULL-ARITY `<init>` -- no marker+mask overload. */
        private fun classWithOnlyFullArityInit(): ByteArray = with(ClassWriter(0)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC,
                "kettle/sample/Sized",
                null,
                "java/lang/Object",
                null,
            )
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(II)V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }
    }

    @Test
    fun `a trailing constructor drop delegates with the dummy last`() {
        // class Sized(w: Int, h: Int = 5) dropping h.
        val forwarder = RuntimeBackingSpec.CtorDefaultForwarder(
            descriptor = Descriptor("(I)V"),
            defaultCtorDescriptor = Descriptor("(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V"),
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        emit(forwarder) shouldEqual
            listOf("ALOAD 0", "ILOAD 1", "ICONST_0", "LDC 2", "ACONST_NULL", "INVOKESPECIAL", "RETURN")
    }

    @Test
    fun `a companion apply allocates the root and returns it after the marker+mask constructor call`() {
        // data class Point(x: Int, y: Int = 2) dropping y: the companion's own slot 0 is skipped, the supplied
        // x is read from slot 1, and the freshly constructed instance is returned.
        val forwarder = RuntimeBackingSpec.CtorDefaultForwarder(
            descriptor = Descriptor("(I)V"),
            defaultCtorDescriptor = Descriptor("(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V"),
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        with(Recorder()) {
            emitApplyBody(forwarder, JvmInternalName("kettle/sample/Point"))
            insns
        } shouldEqual
            listOf(
                "NEW kettle/sample/Point",
                "DUP",
                "ILOAD 1",
                "ICONST_0",
                "LDC 2",
                "ACONST_NULL",
                "INVOKESPECIAL",
                "ARETURN",
            )
    }

    @Test
    fun `a data-class spec keeps its reduced companion applies through render and parse`() {
        val forwarder = RuntimeBackingSpec.CtorDefaultForwarder(
            descriptor = Descriptor("(I)V"),
            defaultCtorDescriptor = Descriptor("(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V"),
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        val spec = RuntimeBackingSpec.CaseClass(
            rootInternalName = JvmInternalName("kettle/sample/Point"),
            moduleInternalName = JvmInternalName("kettle/sample/Point\$"),
            simpleName = NES("Point"),
            accessors = [
                RuntimeBackingSpec.Accessor(NES("x"), Descriptor("I")),
                RuntimeBackingSpec.Accessor(NES("y"), Descriptor("I")),
            ],
            ctorDefaultApplies = [forwarder],
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `a NON-trailing constructor drop interleaves the dummy at its original position`() {
        // class Middle(a: Int, b: Int = 1, c: Int) dropping b: the dummy sits BETWEEN the two loads, and
        // the second supplied parameter is read from slot 2, not slot 3.
        val forwarder = RuntimeBackingSpec.CtorDefaultForwarder(
            descriptor = Descriptor("(II)V"),
            defaultCtorDescriptor = Descriptor("(IIIILkotlin/jvm/internal/DefaultConstructorMarker;)V"),
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        emit(forwarder, rootInternalName = JvmInternalName("kettle/sample/Middle")) shouldEqual
            listOf("ALOAD 0", "ILOAD 1", "ICONST_0", "ILOAD 2", "LDC 2", "ACONST_NULL", "INVOKESPECIAL", "RETURN")
    }

    @Test
    fun `a wide constructor parameter advances local slots by its real JVM size`() {
        // class Wide(a: Long, b: Long = 1L, c: Long) dropping b: the second supplied parameter must be at
        // slot 3, not slot 2, because a long occupies two slots.
        val forwarder = RuntimeBackingSpec.CtorDefaultForwarder(
            descriptor = Descriptor("(JJ)V"),
            defaultCtorDescriptor = Descriptor("(JJJILkotlin/jvm/internal/DefaultConstructorMarker;)V"),
            mask = 2,
            droppedParamDescriptors = [Descriptor("J")],
        )
        emit(forwarder, rootInternalName = JvmInternalName("kettle/sample/Wide")) shouldEqual
            listOf("ALOAD 0", "LLOAD 1", "LCONST_0", "LLOAD 3", "LDC 2", "ACONST_NULL", "INVOKESPECIAL", "RETURN")
    }

    @Test
    fun `verify skips -- never crashes -- when the real marker+mask constructor is absent`() {
        val forwarder = RuntimeBackingSpec.CtorDefaultForwarder(
            descriptor = Descriptor("(I)V"),
            defaultCtorDescriptor = Descriptor("(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V"),
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        val rootBytes = classWithOnlyFullArityInit()

        val reason = CtorDefaultForwarderRuntimeBacking.verify(forwarder, rootBytes)
        reason.shouldNotBeNull()
        reason.shouldNotBeNull() shouldContain forwarder.defaultCtorDescriptor.toString()

        val spec = RuntimeBackingSpec.CtorDefaultForward(
            rootInternalName = JvmInternalName("kettle/sample/Sized"),
            moduleInternalName = null,
            simpleName = NES("Sized"),
            ctorDefaultForwarders = [forwarder],
        )
        val result = CtorDefaultForwarderRuntimeBacking.apply(spec, rootBytes)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
    }

    @Test
    fun `pass integration -- RuntimeBackingPass dispatches a CTOR_DEFAULT_FORWARD sidecar to CtorDefaultForwarderRuntimeBacking`(
        @TempDir tempDir: Path,
    ) {
        val forwarder = RuntimeBackingSpec.CtorDefaultForwarder(
            descriptor = Descriptor("(I)V"),
            defaultCtorDescriptor = Descriptor("(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V"),
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        val spec = RuntimeBackingSpec.CtorDefaultForward(
            rootInternalName = JvmInternalName("kettle/sample/Sized"),
            moduleInternalName = null,
            simpleName = NES("Sized"),
            ctorDefaultForwarders = [forwarder],
        )
        val rootBytes = classWithOnlyFullArityInit()
        val classFile = tempDir.resolve("kettle/sample/Sized.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, rootBytes)

        val expected = CtorDefaultForwarderRuntimeBacking.apply(spec, rootBytes)
        expected.shouldBeInstanceOf<BackingResult.Skipped>()

        val sidecar =
            tempDir.resolve("kettle/sample/Sized.ctor_default_forward.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        sidecar.shouldNotExist()
        report.verified.shouldBeEmpty()
        report.skipped shouldEqual listOf(expected.reason)
        report.backed.shouldBeEmpty()
        Files.readAllBytes(classFile).toList() shouldEqual rootBytes.toList()
    }
}
