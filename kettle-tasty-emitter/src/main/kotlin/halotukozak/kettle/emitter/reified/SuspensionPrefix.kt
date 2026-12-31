package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.ReifiedSuspendContinuation.SpillKind
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Label

/**
 * A host local set before a suspension: its spill [kind] and, for a reference, the type its value was cast to. A local
 * that holds the `null` constant is [isNull]: it has no type to be narrowed to, so a resumption sets it to `null` again.
 */
internal data class PrefixLocal(
    val kind: SpillKind,
    val narrowTo: JvmInternalName? = null,
    val isNull: Boolean = false,
)

/**
 * An operand stack entry: its [kind], and for a reference the [type] it is known to have, or null when it is not
 * known. An [uninitialized] entry is a `new` whose constructor has not run yet.
 */
internal class StackValue(
    val kind: SpillKind,
    val type: JvmInternalName? = null,
    val uninitialized: Boolean = false,
    val isNull: Boolean = false,
) {
    val slots: Int get() = if (kind == SpillKind.LONG || kind == SpillKind.DOUBLE) 2 else 1
}

/** The operand stack and the locals known to be set on every path that reaches a point. */
private class FlowState(val stack: List<StackValue>, val locals: Map<Int, PrefixLocal>,)

/**
 * The instructions of a host, tracked for the typed operand stack they leave and the locals they set, so that the
 * state at each suspending call can be read off. Forward jumps are followed: the state at a jump is kept for its
 * target and merged with the state that falls through to it, so only locals set on every path count as set. A
 * backward jump must meet the operand stack its target had.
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

    private var reachable = true
    private val pending = mutableMapOf<Label, FlowState>()
    private val labelSteps = mutableMapOf<Label, Int>()
    private val labelLocals = mutableMapOf<Label, Map<Int, PrefixLocal>>()
    private val labelStacks = mutableMapOf<Label, List<SpillKind>>()
    private val handlers = mutableMapOf<Label, Handler>()
    private val storeLog = mutableListOf<Pair<Int, Int>>()
    private var step = 0

    /** Slots that two paths reaching a label filled with different types; a call must not be made while one is set. */
    private val ambiguous = mutableSetOf<Int>()

    private class Handler(
        val start: Label,
        val end: Label,
        val type: JvmInternalName
    )

    var refusal: String? = null
        private set

    /** Set by a loop that assigns a local holding `null` at its head, wherever in the method the loop is. */
    var nullAssignedInLoop: String? = null
        private set

    /** The host locals known to be set here, by host local index. */
    private var locals = linkedMapOf<Int, PrefixLocal>().also { it.putAll(parameters) }

    fun localsSnapshot(): Map<Int, PrefixLocal> = locals.toMap()

    /** Whether a local holds different types on different paths, so that it cannot be kept across a suspension. */
    val hasAmbiguousLocal: Boolean get() = ambiguous.isNotEmpty()

    fun tryCatch(
        start: Label,
        end: Label,
        handler: Label,
        type: JvmInternalName
    ) {
        handlers.putIfAbsent(handler, Handler(start, end, type))
    }

    fun jump(opcode: Opcode, label: Label) {
        step++
        when (opcode.underlying) {
            Opcode.GOTO.underlying -> Unit

            Opcode.IFEQ.underlying, Opcode.IFNE.underlying, Opcode.IFLT.underlying, Opcode.IFGE.underlying,
            Opcode.IFGT.underlying, Opcode.IFLE.underlying, Opcode.IFNULL.underlying, Opcode.IFNONNULL.underlying,
            -> popSlots(1)

            in Opcode.IF_ICMPEQ.underlying..Opcode.IF_ACMPNE.underlying -> popSlots(2)

            else -> unsupported("the jump $opcode before the suspension")
        }
        val state = FlowState(values.toList(), locals.toMap())
        if (label in labelSteps) backEdge(label, state) else reach(label, state)
        if (opcode == Opcode.GOTO) reachable = false
    }

    fun label(label: Label) {
        step++
        labelSteps[label] = step
        val incoming = pending.remove(label)
        val handler = handlers[label]
        when {
            reachable && incoming != null -> adopt(merge(FlowState(values.toList(), locals.toMap()), incoming))

            !reachable && incoming != null -> adopt(incoming)

            !reachable && handler != null -> adopt(handlerState(handler))

            !reachable -> {
                unsupported("code that no jump of the host reaches before the suspension")
                reachable = true
            }
        }
        labelLocals[label] = locals.toMap()
        labelStacks[label] = values.map { it.kind }
    }

    /** `return` and `athrow` end the path; what the instruction takes off the stack goes with it. */
    private fun terminate(opcode: Opcode) {
        step++
        when (opcode.underlying) {
            Opcode.RETURN.underlying -> Unit
            Opcode.LRETURN.underlying, Opcode.DRETURN.underlying -> popSlots(2)
            else -> popSlots(1)
        }
        reachable = false
    }

    private fun backEdge(head: Label, state: FlowState) {
        if (state.stack.map { it.kind } != labelStacks[head]) unsupported("a loop that keeps a different operand stack")
        val atHead = labelLocals[head].orEmpty()
        if (state.locals.any { (slot, local) -> atHead[slot]?.isNull == true && !local.isNull }) {
            nullAssignedInLoop = "a loop assigns a local that holds null at its head"
            return
        }
    }

    private fun reach(label: Label, state: FlowState) {
        val known = pending[label]
        pending[label] = if (known == null) state else merge(known, state)
    }

    private fun adopt(state: FlowState) {
        values.clear()
        values += state.stack
        locals = linkedMapOf<Int, PrefixLocal>().also { it.putAll(state.locals) }
        reachable = true
    }

    private fun handlerState(handler: Handler): FlowState {
        val from = labelSteps[handler.start]
        val until = labelSteps[handler.end]
        val atStart = labelLocals[handler.start]
        if (from == null || until == null || atStart == null) {
            unsupported("an exception handler whose try range is not known")
            return FlowState(emptyList(), emptyMap())
        }
        val rewritten = storeLog.filter { (at, _) -> at in from..until }.map { it.second }.toSet()
        if (rewritten.any { atStart[it]?.isNull == true }) {
            unsupported("a local holding null before a try is assigned inside it")
        }
        return FlowState(
            listOf(StackValue(SpillKind.OBJECT, handler.type)),
            atStart.filterKeys { it !in rewritten },
        )
    }

    private fun merge(first: FlowState, second: FlowState): FlowState {
        if (first.stack.size != second.stack.size ||
            first.stack.zip(second.stack).any { (a, b) -> a.kind != b.kind || a.uninitialized != b.uninitialized }
        ) {
            unsupported("operand stacks of different shapes meeting at a label")
            return first
        }
        val stack = first.stack.zip(second.stack).map { (a, b) ->
            if (a.type == b.type && a.isNull == b.isNull) a else StackValue(a.kind, null, a.uninitialized)
        }
        val merged = linkedMapOf<Int, PrefixLocal>()
        for ((slot, local) in first.locals) {
            val other = second.locals[slot] ?: continue
            if (local == other) {
                merged[slot] = local
            } else {
                ambiguous += slot
            }
        }
        return FlowState(stack, merged)
    }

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
        uninitialized: Boolean = false,
        isNull: Boolean = false,
    ) {
        values += StackValue(kind, type, uninitialized, isNull)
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
        step++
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

            Opcode.ALOAD.underlying -> push(
                SpillKind.OBJECT,
                locals[local]?.narrowTo,
                isNull = locals[local]?.isNull == true,
            )

            else -> unsupported("a local instruction $opcode before the suspension")
        }
    }

    fun instruction(opcode: Opcode) {
        val underlying = opcode.underlying
        when (underlying) {
            in Opcode.IRETURN.underlying..Opcode.RETURN.underlying, Opcode.ATHROW.underlying -> terminate(opcode)
            Opcode.NOP.underlying -> Unit
            Opcode.ACONST_NULL.underlying -> push(SpillKind.OBJECT, JvmTypes.OBJECT, isNull = true)
            in Opcode.ICONST_M1.underlying..Opcode.ICONST_5.underlying -> push(SpillKind.INT)
            in Opcode.LCONST_0.underlying..Opcode.LCONST_1.underlying -> push(SpillKind.LONG)
            in Opcode.FCONST_0.underlying..Opcode.FCONST_2.underlying -> push(SpillKind.FLOAT)
            in Opcode.DCONST_0.underlying..Opcode.DCONST_1.underlying -> push(SpillKind.DOUBLE)
            Opcode.DUP.underlying -> duplicate()
            Opcode.POP.underlying -> popSlots(1)
            in Opcode.IADD.underlying..Opcode.LXOR.underlying -> arithmetic(underlying)
            else -> unsupported("the instruction $opcode before the suspension")
        }
    }

    private fun arithmetic(underlying: Int) {
        when (underlying) {
            in Opcode.INEG.underlying..Opcode.DNEG.underlying -> Unit

            in Opcode.IADD.underlying..Opcode.DREM.underlying -> {
                val kind = ARITHMETIC_KINDS[(underlying - Opcode.IADD.underlying) % ARITHMETIC_KINDS.size]
                popSlots(kind.slotsOf() * 2)
                push(kind)
            }

            in Opcode.ISHL.underlying..Opcode.LUSHR.underlying -> {
                val kind = integralKind(underlying - Opcode.ISHL.underlying)
                popSlots(kind.slotsOf() + 1)
                push(kind)
            }

            else -> {
                val kind = integralKind(underlying - Opcode.IAND.underlying)
                popSlots(kind.slotsOf() * 2)
                push(kind)
            }
        }
    }

    private fun integralKind(offset: Int): SpillKind = if (offset % 2 == 0) SpillKind.INT else SpillKind.LONG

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

    /** The placeholder on top of the stack is replaced by a value of [type]. */
    fun retypeTop(type: JvmInternalName) {
        val top = pop() ?: return
        push(top.kind, type)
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

    private fun noteStore(local: Int) {
        storeLog += step to local
        ambiguous -= local
    }

    private fun storeReference(local: Int) {
        val value = pop() ?: return
        val type = value.type
        if (value.isNull && locals[local] != null) {
            noteStore(local)
        } else if (type == null || value.uninitialized) {
            unsupported("a reference of unknown type stored in a local")
        } else {
            locals[local] = PrefixLocal(SpillKind.OBJECT, type, value.isNull)
            noteStore(local)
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
        noteStore(local)
    }

    private companion object {
        val ARITHMETIC_KINDS = listOf(SpillKind.INT, SpillKind.LONG, SpillKind.FLOAT, SpillKind.DOUBLE)
    }
}
