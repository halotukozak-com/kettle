package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.SpillKind
import halotukozak.kettle.util.Descriptor

/**
 * The instructions of a host up to its first suspending call, tracked for the operand stack they leave and the locals
 * they set.
 *
 * Only loads, constants, primitive stores and plain arithmetic are understood. Anything else makes [refusal] say why
 * the stack at the suspension point cannot be told to hold nothing but the call's arguments, which the variant needs
 * because a resumption re-enters the method with an empty stack.
 */
internal class SuspensionPrefix {
    var depth = 0
        private set

    var refusal: String? = null
        private set

    /** The host locals a primitive store set before the suspension, by host local index. */
    val primitiveLocals = linkedMapOf<Int, SpillKind>()

    private var open = true

    fun close() {
        open = false
    }

    fun unsupported(what: String) {
        if (open && refusal == null) refusal = what
    }

    fun localInstruction(opcode: Opcode, local: Int) {
        if (!open) return
        val underlying = opcode.underlying
        when (underlying) {
            Opcode.ISTORE.underlying -> store(local, SpillKind.INT, 1)

            Opcode.LSTORE.underlying -> store(local, SpillKind.LONG, 2)

            Opcode.FSTORE.underlying -> store(local, SpillKind.FLOAT, 1)

            Opcode.DSTORE.underlying -> store(local, SpillKind.DOUBLE, 2)

            Opcode.ASTORE.underlying -> unsupported("a reference stored in a local before the suspension")

            in Opcode.ILOAD.underlying..Opcode.ALOAD.underlying ->
                depth += if (underlying == Opcode.LLOAD.underlying || underlying == Opcode.DLOAD.underlying) 2 else 1

            else -> unsupported("a local instruction $opcode before the suspension")
        }
    }

    fun instruction(opcode: Opcode) {
        if (!open) return
        val underlying = opcode.underlying
        when (underlying) {
            Opcode.NOP.underlying -> Unit

            Opcode.ACONST_NULL.underlying -> depth += 1

            in Opcode.ICONST_M1.underlying..Opcode.ICONST_5.underlying -> depth += 1

            in Opcode.LCONST_0.underlying..Opcode.LCONST_1.underlying -> depth += 2

            in Opcode.FCONST_0.underlying..Opcode.FCONST_2.underlying -> depth += 1

            in Opcode.DCONST_0.underlying..Opcode.DCONST_1.underlying -> depth += 2

            in Opcode.IADD.underlying..Opcode.DREM.underlying ->
                depth -= SLOTS_BY_ARITHMETIC_KIND[(underlying - Opcode.IADD.underlying) % 4]

            in Opcode.INEG.underlying..Opcode.DNEG.underlying -> Unit

            else -> unsupported("the instruction $opcode before the suspension")
        }
    }

    fun intOperand(opcode: Opcode) {
        if (!open) return
        if (opcode == Opcode.BIPUSH || opcode == Opcode.SIPUSH) {
            depth += 1
        } else {
            unsupported("$opcode before the suspension")
        }
    }

    fun constant(value: Any?) {
        if (open) depth += if (value is Long || value is Double) 2 else 1
    }

    fun fieldInstruction(opcode: Opcode, descriptor: Descriptor) {
        if (!open) return
        if (opcode == Opcode.GETSTATIC) {
            depth += if (descriptor == SpillKind.LONG.descriptor || descriptor == SpillKind.DOUBLE.descriptor) 2 else 1
        } else {
            unsupported("a field write before the suspension")
        }
    }

    /** `InlineMarker.mark(int)`: consumes the constant pushed for it. */
    fun inlineMarker() {
        if (open) depth -= 1
    }

    private fun store(
        local: Int,
        kind: SpillKind,
        slots: Int
    ) {
        depth -= slots
        primitiveLocals[local] = kind
    }

    private companion object {
        val SLOTS_BY_ARITHMETIC_KIND = intArrayOf(1, 2, 1, 2)
    }
}
