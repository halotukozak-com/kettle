package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.SpillKind
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NonEmptyString

/** A host local set before a suspension: its spill [kind] and, for a reference, the type its value was cast to. */
internal data class PrefixLocal(val kind: SpillKind, val narrowTo: JvmInternalName? = null)

/**
 * An operand stack entry: its [kind], and for a reference the [type] it is known to have, or null when it is not
 * known. An [uninitialized] entry is a `new` whose constructor has not run yet.
 */
internal class StackValue(
    val kind: SpillKind,
    val type: JvmInternalName? = null,
    val uninitialized: Boolean = false,
) {
    val slots: Int get() = if (kind == SpillKind.LONG || kind == SpillKind.DOUBLE) 2 else 1
}

/**
 * The straight-line instructions of a host, tracked for the typed operand stack they leave and the locals they set,
 * so that the state at each suspending call can be read off.
 *
 * Only loads, constants, stores, plain arithmetic, field reads, calls and the casts around a suspend result are
 * understood. Anything else makes [refusal] say why the stack at the suspension point cannot be told, which the
 * variant needs because a resumption re-enters the method with an empty stack and has to rebuild the entries below
 * the call's arguments. The refusal sticks, so what a point reads of it is whether anything up to that point was not
 * understood.
 *
 * [parameters] are the host's parameters by local index, for the type of a reference loaded from one.
 */
internal class SuspensionPrefix(private val parameters: Map<Int, PrefixLocal> = emptyMap()) {
    private val values = mutableListOf<StackValue>()

    val stack: List<StackValue> get() = values.toList()

    var refusal: String? = null
        private set

    /** The host locals a store set so far, by host local index. */
    private val locals = linkedMapOf<Int, PrefixLocal>()

    fun localsSnapshot(): Map<Int, PrefixLocal> = locals.toMap()

    /** The suspending call consumed [argumentSlots] of the stack and left the result of type `Object`. */
    fun suspended(argumentSlots: Int) {
        popSlots(argumentSlots)
        push(SpillKind.OBJECT, JvmTypes.OBJECT)
    }

    fun unsupported(what: String) {
        if (refusal == null) refusal = what
    }

    private fun push(
        kind: SpillKind,
        type: JvmInternalName? = null,
        uninitialized: Boolean = false
    ) {
        values += StackValue(kind, type, uninitialized)
    }

    private fun pop(): StackValue? {
        if (values.isEmpty()) {
            unsupported("an operand stack that is shallower than the instructions before the suspension take")
            return null
        }
        return values.removeLast()
    }

    private fun popSlots(slots: Int) {
        var remaining = slots
        while (remaining > 0) {
            val value = pop() ?: return
            remaining -= value.slots
        }
        if (remaining < 0) unsupported("an operand that straddles the arguments of the suspending call")
    }

    private fun pushDescriptor(descriptor: Descriptor) {
        val text = descriptor.toString()
        when (text.first()) {
            'V' -> Unit
            'J' -> push(SpillKind.LONG)
            'F' -> push(SpillKind.FLOAT)
            'D' -> push(SpillKind.DOUBLE)
            'L' -> push(SpillKind.OBJECT, JvmInternalName(text.drop(1).dropLast(1)))
            '[' -> push(SpillKind.OBJECT, JvmInternalName(text))
            else -> push(SpillKind.INT)
        }
    }

    fun localInstruction(opcode: Opcode, local: Int) {
        val underlying = opcode.underlying
        when (underlying) {
            Opcode.ISTORE.underlying -> store(local, SpillKind.INT, 1)
            Opcode.LSTORE.underlying -> store(local, SpillKind.LONG, 2)
            Opcode.FSTORE.underlying -> store(local, SpillKind.FLOAT, 1)
            Opcode.DSTORE.underlying -> store(local, SpillKind.DOUBLE, 2)
            Opcode.ASTORE.underlying -> storeReference(local)
            Opcode.ILOAD.underlying -> push(SpillKind.INT)
            Opcode.LLOAD.underlying -> push(SpillKind.LONG)
            Opcode.FLOAD.underlying -> push(SpillKind.FLOAT)
            Opcode.DLOAD.underlying -> push(SpillKind.DOUBLE)
            Opcode.ALOAD.underlying -> push(SpillKind.OBJECT, (locals[local] ?: parameters[local])?.narrowTo)
            else -> unsupported("a local instruction $opcode before the suspension")
        }
    }

    fun instruction(opcode: Opcode) {
        val underlying = opcode.underlying
        when (underlying) {
            Opcode.NOP.underlying -> Unit

            Opcode.ACONST_NULL.underlying -> push(SpillKind.OBJECT)

            in Opcode.ICONST_M1.underlying..Opcode.ICONST_5.underlying -> push(SpillKind.INT)

            in Opcode.LCONST_0.underlying..Opcode.LCONST_1.underlying -> push(SpillKind.LONG)

            in Opcode.FCONST_0.underlying..Opcode.FCONST_2.underlying -> push(SpillKind.FLOAT)

            in Opcode.DCONST_0.underlying..Opcode.DCONST_1.underlying -> push(SpillKind.DOUBLE)

            Opcode.DUP.underlying -> duplicate()

            in Opcode.IADD.underlying..Opcode.DREM.underlying -> {
                val kind = ARITHMETIC_KINDS[(underlying - Opcode.IADD.underlying) % ARITHMETIC_KINDS.size]
                popSlots(kind.slotsOf() * 2)
                push(kind)
            }

            in Opcode.INEG.underlying..Opcode.DNEG.underlying -> Unit

            else -> unsupported("the instruction $opcode before the suspension")
        }
    }

    private fun SpillKind.slotsOf(): Int = if (this == SpillKind.LONG || this == SpillKind.DOUBLE) 2 else 1

    private fun duplicate() {
        val top = pop() ?: return
        if (top.slots != 1) {
            unsupported("a duplicated two-slot value before the suspension")
            return
        }
        values += top
        values += top
    }

    fun intOperand(opcode: Opcode) {
        if (opcode == Opcode.BIPUSH || opcode == Opcode.SIPUSH) {
            push(SpillKind.INT)
        } else {
            unsupported("$opcode before the suspension")
        }
    }

    fun constant(value: Any?) {
        when (value) {
            is Long -> push(SpillKind.LONG)
            is Double -> push(SpillKind.DOUBLE)
            is Float -> push(SpillKind.FLOAT)
            is Int -> push(SpillKind.INT)
            is String -> push(SpillKind.OBJECT, JvmTypes.STRING)
            else -> push(SpillKind.OBJECT)
        }
    }

    fun fieldInstruction(opcode: Opcode, descriptor: Descriptor) {
        when (opcode) {
            Opcode.GETSTATIC -> pushDescriptor(descriptor)

            Opcode.GETFIELD -> {
                popSlots(1)
                pushDescriptor(descriptor)
            }

            else -> unsupported("a field write before the suspension")
        }
    }

    /** `InlineMarker.mark(int)`: consumes the constant pushed for it. */
    fun inlineMarker() {
        popSlots(1)
    }

    /** `Intrinsics.reifiedOperationMarker(int, String)`: consumes the two constants pushed for it. */
    fun reifiedMarker() {
        popSlots(2)
    }

    /** A `checkcast` is remembered for the store or the unboxing that may follow it. */
    fun typeInstruction(opcode: Opcode, type: JvmInternalName) {
        when (opcode) {
            Opcode.CHECKCAST -> {
                popSlots(1)
                push(SpillKind.OBJECT, type)
            }

            Opcode.INSTANCEOF -> {
                popSlots(1)
                push(SpillKind.INT)
            }

            Opcode.NEW -> {
                push(SpillKind.OBJECT, type, uninitialized = true)
            }

            else -> unsupported("a type instruction before the suspension")
        }
    }

    /** A call: it takes its arguments and receiver off the stack and leaves what it returns. */
    fun call(
        opcode: Opcode,
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
    ) {
        popSlots(Type.getArgumentTypes(descriptor).sumOf { it.size })
        if (opcode == Opcode.INVOKESTATIC) {
            pushDescriptor(Type.getReturnType(descriptor).descriptor)
            return
        }
        val receiver = pop()
        if (opcode == Opcode.INVOKESPECIAL && name == CONSTRUCTOR_NAME && receiver != null) {
            initialize(receiver, owner)
        } else {
            pushDescriptor(Type.getReturnType(descriptor).descriptor)
        }
    }

    /** `invokedynamic`, such as a string concatenation: arguments in, one result out. */
    fun dynamic(descriptor: Descriptor) {
        popSlots(Type.getArgumentTypes(descriptor).sumOf { it.size })
        pushDescriptor(Type.getReturnType(descriptor).descriptor)
    }

    private fun initialize(receiver: StackValue, owner: JvmInternalName) {
        if (!receiver.uninitialized) {
            unsupported("a constructor call on a value that was not just created")
            return
        }
        val ready = StackValue(SpillKind.OBJECT, owner)
        for (index in values.indices) if (values[index] === receiver) values[index] = ready
    }

    private fun storeReference(local: Int) {
        val value = pop() ?: return
        val type = value.type
        if (type == null || value.uninitialized) {
            unsupported("a reference of unknown type stored in a local")
        } else {
            locals[local] = PrefixLocal(SpillKind.OBJECT, type)
        }
    }

    private fun store(
        local: Int,
        kind: SpillKind,
        slots: Int,
        narrowTo: JvmInternalName? = null,
    ) {
        popSlots(slots)
        locals[local] = PrefixLocal(kind, narrowTo)
    }

    private companion object {
        val ARITHMETIC_KINDS = listOf(SpillKind.INT, SpillKind.LONG, SpillKind.FLOAT, SpillKind.DOUBLE)
    }
}
