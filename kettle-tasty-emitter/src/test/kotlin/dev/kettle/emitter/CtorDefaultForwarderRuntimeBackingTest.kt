package dev.kettle.emitter

// DEFARG-03, ctor default abi: marker-mask (14-DEFARG-VERDICT.md)

import dev.kettle.emitter.classfile.CtorDefaultForwarderRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * ASM-level proof for [CtorDefaultForwarderRuntimeBacking.emitBody] (DEFARG-03, Phase 14): every dropped
 * constructor parameter's dummy is interleaved at its ORIGINAL declaration position, driven by
 * [RuntimeBackingSpec.CtorDefaultForwarder.mask] + the real marker+mask `<init>` descriptor, local slots
 * advance by the real JVM argument size, and the final invoke is `INVOKESPECIAL` into kotlinc's own real
 * second `<init>` (never `INVOKESTATIC` -- a JVM `<init>` can never be `INVOKESTATIC`d, so no `<init>$default`
 * static method ever exists). Mirrors [DefaultForwarderRuntimeBackingTest]'s own instruction-list idiom.
 */
class CtorDefaultForwarderRuntimeBackingTest {
    /** Records the exact instruction stream [CtorDefaultForwarderRuntimeBacking.emitBody] writes, as printable strings. */
    private class Recorder : MethodVisitor(Opcodes.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitVarInsn(
            opcode: Int,
            varIndex: Int,
        ) {
            insns += "${opcodeName(opcode)} $varIndex"
        }

        override fun visitInsn(opcode: Int) {
            insns += opcodeName(opcode)
        }

        override fun visitLdcInsn(value: Any?) {
            insns += "LDC $value"
        }

        override fun visitMethodInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
            isInterface: Boolean,
        ) {
            insns += opcodeName(opcode)
        }
    }

    private fun emit(forwarder: RuntimeBackingSpec.CtorDefaultForwarder, rootInternalName: String = "kettle/sample/Sized"): List<String> {
        val recorder = Recorder()
        CtorDefaultForwarderRuntimeBacking.emitBody(recorder, forwarder, rootInternalName)
        return recorder.insns
    }

    companion object {
        private fun opcodeName(op: Int): String =
            when (op) {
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
                else -> "OP_$op"
            }

        /** A minimal, real ASM-built class declaring only the FULL-ARITY `<init>` -- no marker+mask overload. */
        private fun classWithOnlyFullArityInit(): ByteArray {
            val writer = ClassWriter(0)
            writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "kettle/sample/Sized", null, "java/lang/Object", null)
            val mv = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(II)V", null, null)
            mv.visitCode()
            mv.visitVarInsn(Opcodes.ALOAD, 0)
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            mv.visitInsn(Opcodes.RETURN)
            mv.visitMaxs(0, 0)
            mv.visitEnd()
            writer.visitEnd()
            return writer.toByteArray()
        }
    }

    @Test
    fun `a trailing constructor drop delegates with the dummy last`() {
        // class Sized(w: Int, h: Int = 5) dropping h.
        val forwarder =
            RuntimeBackingSpec.CtorDefaultForwarder(
                descriptor = "(I)V",
                defaultCtorDescriptor = "(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        assertEquals(
            listOf("ALOAD 0", "ILOAD 1", "ICONST_0", "LDC 2", "ACONST_NULL", "INVOKESPECIAL", "RETURN"),
            emit(forwarder),
        )
    }

    @Test
    fun `a NON-trailing constructor drop interleaves the dummy at its original position`() {
        // class Middle(a: Int, b: Int = 1, c: Int) dropping b: the dummy sits BETWEEN the two loads, and
        // the second supplied parameter is read from slot 2, not slot 3.
        val forwarder =
            RuntimeBackingSpec.CtorDefaultForwarder(
                descriptor = "(II)V",
                defaultCtorDescriptor = "(IIIILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        assertEquals(
            listOf("ALOAD 0", "ILOAD 1", "ICONST_0", "ILOAD 2", "LDC 2", "ACONST_NULL", "INVOKESPECIAL", "RETURN"),
            emit(forwarder, rootInternalName = "kettle/sample/Middle"),
        )
    }

    @Test
    fun `a wide constructor parameter advances local slots by its real JVM size`() {
        // class Wide(a: Long, b: Long = 1L, c: Long) dropping b: the second supplied parameter must be at
        // slot 3, not slot 2, because a long occupies two slots.
        val forwarder =
            RuntimeBackingSpec.CtorDefaultForwarder(
                descriptor = "(JJ)V",
                defaultCtorDescriptor = "(JJJILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                mask = 2,
                droppedParamDescriptors = listOf("J"),
            )
        assertEquals(
            listOf("ALOAD 0", "LLOAD 1", "LCONST_0", "LLOAD 3", "LDC 2", "ACONST_NULL", "INVOKESPECIAL", "RETURN"),
            emit(forwarder, rootInternalName = "kettle/sample/Wide"),
        )
    }

    @Test
    fun `verify skips -- never crashes -- when the real marker+mask constructor is absent`() {
        val forwarder =
            RuntimeBackingSpec.CtorDefaultForwarder(
                descriptor = "(I)V",
                defaultCtorDescriptor = "(IIILkotlin/jvm/internal/DefaultConstructorMarker;)V",
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        val rootBytes = classWithOnlyFullArityInit()

        val reason = CtorDefaultForwarderRuntimeBacking.verify(forwarder, rootBytes)
        assertNotNull(reason, "verify must return a non-null skip reason when the marker+mask <init> is absent")
        assertTrue(
            reason!!.contains(forwarder.defaultCtorDescriptor),
            "the skip reason must mention the expected descriptor; got: $reason",
        )

        val spec =
            RuntimeBackingSpec(
                kind = RuntimeBackingKind.CTOR_DEFAULT_FORWARD,
                rootInternalName = "kettle/sample/Sized",
                moduleInternalName = "",
                simpleName = "Sized",
                ctorDefaultForwarders = listOf(forwarder),
            )
        val result = CtorDefaultForwarderRuntimeBacking.apply(spec, rootBytes)
        assertTrue(
            result is CtorDefaultForwarderRuntimeBacking.BackingResult.Skipped,
            "apply must report the missing target as skipped, never throw; got: $result",
        )
    }
}
