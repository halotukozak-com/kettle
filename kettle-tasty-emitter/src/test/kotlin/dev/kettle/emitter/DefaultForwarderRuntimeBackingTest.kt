package dev.kettle.emitter

import dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking
import dev.kettle.emitter.classfile.DefaultReceiverSource
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * ASM-level proof for [DefaultForwarderRuntimeBacking.emitBody] (FIDELITY-01 / DEFARG-02): every dropped
 * parameter's dummy is interleaved at its ORIGINAL declaration position, driven by
 * [RuntimeBackingSpec.DefaultForwarder.mask] + the real `$default` descriptor, and local slots advance by
 * the real JVM argument size (a `long` occupies two).
 *
 * These tests assert on a concrete, printable instruction list (opcode + var-slot index), never on "it
 * worked". [TRAILING_DROP_INSTRUCTIONS] is the pre-DEFARG-02 output for a strict trailing drop: DEFARG-02's
 * generalization is provably a no-op for the Phase 11 FIDELITY-01a mechanism, so any future change that
 * breaks byte-identity for a trailing drop fails HERE first.
 */
class DefaultForwarderRuntimeBackingTest {
    /** Records the exact instruction stream [DefaultForwarderRuntimeBacking.emitBody] writes, as printable strings. */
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

        override fun visitFieldInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
        ) {
            insns += "GETFIELD-LIKE $owner.$name"
        }

        override fun visitMethodInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
            isInterface: Boolean,
        ) {
            insns += "INVOKESTATIC $owner.$name$descriptor"
        }
    }

    private fun emit(forwarder: RuntimeBackingSpec.DefaultForwarder): List<String> {
        val recorder = Recorder()
        DefaultForwarderRuntimeBacking.emitBody(recorder, forwarder)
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
                Opcodes.IRETURN -> "IRETURN"
                Opcodes.LRETURN -> "LRETURN"
                Opcodes.ARETURN -> "ARETURN"
                else -> "OP_$op"
            }

        /**
         * The exact instruction list the pre-DEFARG-02 `emitBody` emitted for a strict trailing single drop
         * (`fun f(a: Int, b: Int = 1)` dropping `b`): load the one supplied param, push one dummy, mask,
         * marker, invoke, return. DEFARG-02's per-position interleaving MUST reproduce this byte-for-byte —
         * a regression in the FIDELITY-01a mechanism fails this assertion first.
         */
        private val TRAILING_DROP_INSTRUCTIONS =
            listOf(
                "ILOAD 1",
                "ICONST_0",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(IIILjava/lang/Object;)I",
                "IRETURN",
            )
    }

    @Test
    fun `a trailing single drop emits byte-identical bytecode to the pre-DEFARG-02 shape`() {
        val forwarder =
            RuntimeBackingSpec.DefaultForwarder(
                name = "f",
                descriptor = "(I)I",
                hostInternalName = "kettle/sample/F",
                defaultMethodDescriptor = "(IIILjava/lang/Object;)I",
                receiverSource = DefaultReceiverSource.NONE,
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        assertEquals(TRAILING_DROP_INSTRUCTIONS, emit(forwarder))
    }

    @Test
    fun `a NON-trailing single drop puts the dummy at the dropped parameter's original position`() {
        // fun f(a: Int, b: Int = 1, c: Int) dropping b: the dummy sits BETWEEN the two loads, and the
        // second supplied parameter is read from slot 2, not slot 3.
        val forwarder =
            RuntimeBackingSpec.DefaultForwarder(
                name = "f",
                descriptor = "(II)I",
                hostInternalName = "kettle/sample/F",
                defaultMethodDescriptor = "(IIIILjava/lang/Object;)I",
                receiverSource = DefaultReceiverSource.NONE,
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        assertEquals(
            listOf(
                "ILOAD 1",
                "ICONST_0",
                "ILOAD 2",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(IIIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `a non-trailing drop of a wide (long) parameter advances local slots correctly`() {
        // fun f(a: Long, b: Long = 1L, c: Long) dropping b: the second supplied parameter must be at slot 3,
        // not slot 2, because a long occupies two slots. This catches a naive `slot = i + 1` implementation.
        val forwarder =
            RuntimeBackingSpec.DefaultForwarder(
                name = "f",
                descriptor = "(JJ)J",
                hostInternalName = "kettle/sample/F",
                defaultMethodDescriptor = "(JJJILjava/lang/Object;)J",
                receiverSource = DefaultReceiverSource.NONE,
                mask = 2,
                droppedParamDescriptors = listOf("J"),
            )
        assertEquals(
            listOf(
                "LLOAD 1",
                "LCONST_0",
                "LLOAD 3",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(JJJILjava/lang/Object;)J",
                "LRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `an instance-method forwarder still loads its receiver first`() {
        // Same as the non-trailing Int case but an instance method: receiverCount = 1 offsets defaultArgTypes
        // indexing but NOT the local-slot counter (slot 0 is this new method's own `this`, supplied params
        // still start at slot 1).
        val forwarder =
            RuntimeBackingSpec.DefaultForwarder(
                name = "f",
                descriptor = "(II)I",
                hostInternalName = "kettle/sample/Box",
                defaultMethodDescriptor = "(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                receiverSource = DefaultReceiverSource.ALOAD_THIS,
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        assertEquals(
            listOf(
                "ALOAD 0",
                "ILOAD 1",
                "ICONST_0",
                "ILOAD 2",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/Box.f$default(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `an extension-function forwarder loads its own receiver from local slot 1, never this or GETSTATIC -- DEFAULTBRIDGE-01`() {
        // fun Box.f(a: Int, b: Int = 1): Int, dropping b (mask=2): the receiver is THIS NEW METHOD's own
        // first declared parameter, loaded via ALOAD from slot 1 -- the supplied param `a` must come from
        // slot 2, not slot 1, the exact off-by-one this test exists to catch.
        val forwarder =
            RuntimeBackingSpec.DefaultForwarder(
                name = "f",
                descriptor = "(Lkettle/sample/Box;I)I",
                hostInternalName = "kettle/sample/F",
                defaultMethodDescriptor = "(Lkettle/sample/Box;IIILjava/lang/Object;)I",
                receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        assertEquals(
            listOf(
                "ALOAD 1",
                "ILOAD 2",
                "ICONST_0",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(Lkettle/sample/Box;IIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `a NON-trailing drop through an extension receiver keeps the dummy at its original position, slots shifted by the receiver`() {
        // fun Box.f(a: Int, b: Int = 1, c: Int): Int, dropping b: receiver first (slot 1), `a` from slot 2,
        // dummy for `b`, then `c` from slot 3 -- not appended, not collapsed onto the receiver's slot.
        val forwarder =
            RuntimeBackingSpec.DefaultForwarder(
                name = "f",
                descriptor = "(Lkettle/sample/Box;II)I",
                hostInternalName = "kettle/sample/F",
                defaultMethodDescriptor = "(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
                mask = 2,
                droppedParamDescriptors = listOf("I"),
            )
        assertEquals(
            listOf(
                "ALOAD 1",
                "ILOAD 2",
                "ICONST_0",
                "ILOAD 3",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }
}
