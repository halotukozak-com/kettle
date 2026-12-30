package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.SpillKind
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName

/** A host local set before a suspension: its spill [kind] and, for a reference, the type its value was cast to. */
internal data class PrefixLocal(val kind: SpillKind, val narrowTo: JvmInternalName? = null)

/**
 * The straight-line instructions of a host, tracked for the operand stack they leave and the locals they set, so that
 * the state at each suspending call can be read off.
 *
 * Only loads, constants, stores, plain arithmetic and the unboxing of a suspend result are understood. Anything else
 * makes [refusal] say why the stack at the suspension point cannot be told to hold nothing but the call's arguments,
 * which the variant needs because a resumption re-enters the method with an empty stack. The refusal sticks, so what a
 * point reads of it is whether anything up to that point was not understood.
 */
internal class SuspensionPrefix {
    var depth = 0
        private set

    var refusal: String? = null
        private set

    /** The host locals a store set so far, by host local index. */
    private val locals = linkedMapOf<Int, PrefixLocal>()

    private var castTo: JvmInternalName? = null

    fun localsSnapshot(): Map<Int, PrefixLocal> = locals.toMap()

    /** The suspending call consumed [argumentSlots] of the stack and left the result of type `Object`. */
    fun suspended(argumentSlots: Int) {
        castTo = null
        depth += 1 - argumentSlots
    }

    fun unsupported(what: String) {
        castTo = null
        if (refusal == null) refusal = what
    }

    private fun takeCast(): JvmInternalName? = castTo.also { castTo = null }

    fun localInstruction(opcode: Opcode, local: Int) {
        val cast = takeCast()
        val underlying = opcode.underlying
        when (underlying) {
            Opcode.ISTORE.underlying -> store(local, SpillKind.INT, 1)

            Opcode.LSTORE.underlying -> store(local, SpillKind.LONG, 2)

            Opcode.FSTORE.underlying -> store(local, SpillKind.FLOAT, 1)

            Opcode.DSTORE.underlying -> store(local, SpillKind.DOUBLE, 2)

            Opcode.ASTORE.underlying ->
                if (cast ==
                    null
                ) {
                    unsupported("a reference stored in a local without a cast")
                } else {
                    store(local, SpillKind.OBJECT, 1, cast)
                }

            in Opcode.ILOAD.underlying..Opcode.ALOAD.underlying ->
                depth += if (underlying == Opcode.LLOAD.underlying || underlying == Opcode.DLOAD.underlying) 2 else 1

            else -> unsupported("a local instruction $opcode before the suspension")
        }
    }

    fun instruction(opcode: Opcode) {
        castTo = null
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
        castTo = null
        if (opcode == Opcode.BIPUSH || opcode == Opcode.SIPUSH) {
            depth += 1
        } else {
            unsupported("$opcode before the suspension")
        }
    }

    fun constant(value: Any?) {
        castTo = null
        depth += if (value is Long || value is Double) 2 else 1
    }

    fun fieldInstruction(opcode: Opcode, descriptor: Descriptor) {
        castTo = null
        if (opcode == Opcode.GETSTATIC) {
            depth += if (descriptor == SpillKind.LONG.descriptor || descriptor == SpillKind.DOUBLE.descriptor) 2 else 1
        } else {
            unsupported("a field write before the suspension")
        }
    }

    /** `InlineMarker.mark(int)`: consumes the constant pushed for it. */
    fun inlineMarker() {
        castTo = null
        depth -= 1
    }

    /** A `checkcast` is remembered for the store or the unboxing that may follow it; any other type instruction is not understood. */
    fun typeInstruction(opcode: Opcode, type: JvmInternalName) {
        if (opcode == Opcode.CHECKCAST) {
            castTo = type
        } else {
            unsupported("a type instruction before the suspension")
        }
    }

    /** The unboxing `Number.intValue()` that kotlinc applies right after the cast of a suspend result; any other call is not understood. */
    fun call(
        opcode: Opcode,
        owner: JvmInternalName,
        descriptor: Descriptor
    ) {
        val cast = takeCast()
        val returned = Type.getReturnType(descriptor)
        val unboxing = opcode == Opcode.INVOKEVIRTUAL && owner == cast && Type.getArgumentTypes(descriptor).isEmpty() &&
            returned.sort !in NON_PRIMITIVE_SORTS
        if (unboxing) depth += returned.size - 1 else unsupported("a call before the suspension")
    }

    private fun store(
        local: Int,
        kind: SpillKind,
        slots: Int,
        narrowTo: JvmInternalName? = null,
    ) {
        depth -= slots
        locals[local] = PrefixLocal(kind, narrowTo)
    }

    private companion object {
        val NON_PRIMITIVE_SORTS = setOf(Type.Sort.OBJECT, Type.Sort.ARRAY, Type.Sort.VOID)
        val SLOTS_BY_ARITHMETIC_KIND = intArrayOf(1, 2, 1, 2)
    }
}
