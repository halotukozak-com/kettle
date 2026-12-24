package halotukozak.kettle.metadata

import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.IincInsnNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.LabelNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.VarInsnNode

/**
 * Recognises a `suspend inline fun <reified R> f(a)` that does nothing but call a compiled overload of the same name
 * taking one extra parameter, `f(a, Info(R::class, typeOf<R>()))`. kotlinc inlines that overload into the host, so the
 * host holds a copy of its body with state-machine-free suspension points that no variant can replay, but the overload's
 * own `$$forInline` body is the same copy over its own parameters. The host is a pure delegation when it is that copy
 * behind a prologue that only builds the extra argument from reified markers.
 */
internal object ReifiedDelegation {
    /**
     * The descriptor of the overload that the static host [jvmName]`[descriptor]` delegates to, or null when it is not
     * a pure delegation to exactly one public static overload. A host with defaulted parameters qualifies only when its
     * `$default` bridge is the standard one, see [isStandardDefaultBridge].
     */
    internal fun overloadOf(
        bytes: ByteArray,
        jvmName: NonEmptyString,
        descriptor: Descriptor
    ): Descriptor? {
        val node = ClassNode().also {
            ClassReader(bytes).accept(it, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        }
        val host = node.methods.firstOrNull { it.name == jvmName.toString() && it.desc == descriptor.toString() }
            ?: return null
        val isDelegationCandidate = host.access and Opcodes.ACC_STATIC != 0 &&
            host.desc.endsWith(SUSPEND_DESCRIPTOR_TAIL) && hasStandardDefaultBridgeOrNone(node, host)
        if (!isDelegationCandidate) return null
        val delegates = node.methods
            .filter { it.name == host.name && it.isPublicStatic() && it.desc != host.desc }
            .filter { it.takesOneMoreParameterThan(host) }
            .filter { overload ->
                val inlined = node.methods.singleOrNull {
                    it.name == "${host.name}\$\$forInline" && it.desc == overload.desc
                }
                inlined != null && isPureDelegation(host, overload, inlined)
            }
        return delegates.singleOrNull()?.let { Descriptor(it.desc) }
    }

    private fun hasStandardDefaultBridgeOrNone(node: ClassNode, host: MethodNode): Boolean {
        val arguments = Type.getArgumentTypes(host.desc).toList() + listOf(Type.INT_TYPE, Type.getObjectType(OBJECT))
        val descriptor = Type.getMethodDescriptor(Type.getReturnType(host.desc), *arguments.toTypedArray())
        val bridges = node.methods.filter { it.name == "${host.name}$DEFAULT_SUFFIX" && it.desc == descriptor }
        return bridges.isEmpty() || bridges.singleOrNull()?.let { isStandardDefaultBridge(it, host) } == true
    }

    /**
     * Whether [bridge] is the `$default` bridge kotlinc generates for [host]: for each defaulted parameter in turn the
     * mask test `if (mask and bit != 0) parameter = <constant>`, then exactly the instructions of [host] on the same
     * locals. A default computed by a call or any other code is not a constant and makes the bridge nonstandard.
     */
    private fun isStandardDefaultBridge(bridge: MethodNode, host: MethodNode): Boolean {
        val bridgeStream = streamOf(bridge) ?: return false
        val hostStream = streamOf(host) ?: return false
        val maskSlot = slotsOf(bridge.desc).let { it[it.size - 2] }
        val parameterSlots = slotsOf(host.desc).toSet()
        val nodes = bridgeStream.nodes
        var index = 0
        var previousBit = 0
        while (true) {
            val bit =
                defaultBlockBit(bridgeStream, index, maskSlot, parameterSlots)?.takeIf { it > previousBit } ?: break
            previousBit = bit
            index += DEFAULT_BLOCK_LENGTH
        }
        if (previousBit == 0) return false
        val rest = nodes.drop(index)
        val identity = (0 until bridge.maxLocals).associateWithTo(mutableMapOf()) { it }
        return rest.size == hostStream.nodes.size &&
            instructionsMatch(rest, hostStream.nodes, identity, bridgeStream, hostStream, index) &&
            tryBlocksMatch(bridge, host, bridgeStream, hostStream, index)
    }

    /** The mask bit tested by the default block at [index], or null when the instructions there are not one. */
    private fun defaultBlockBit(
        stream: Stream,
        index: Int,
        maskSlot: Int,
        parameterSlots: Set<Int>
    ): Int? {
        val nodes = stream.nodes
        if (index + DEFAULT_BLOCK_LENGTH > nodes.size) return null
        val load = nodes[index] as? VarInsnNode
        val bit = nodes[index + 1].intConstant()
        val jump = nodes[index + 3] as? JumpInsnNode
        val store = nodes[index + 5] as? VarInsnNode
        val isBlock = load != null && load.opcode == Opcodes.ILOAD && load.`var` == maskSlot &&
            bit != null && Integer.bitCount(bit) == 1 && nodes[index + 2].opcode == Opcodes.IAND &&
            jump != null && jump.opcode == Opcodes.IFEQ &&
            stream.labelIndex[jump.label] == index + DEFAULT_BLOCK_LENGTH &&
            nodes[index + 4].isConstantPush() &&
            store != null && store.opcode in Opcodes.ISTORE..Opcodes.ASTORE && store.`var` in parameterSlots
        return bit.takeIf { isBlock }
    }

    private fun AbstractInsnNode.intConstant(): Int? = when {
        opcode in Opcodes.ICONST_M1..Opcodes.ICONST_5 -> opcode - Opcodes.ICONST_0
        this is IntInsnNode && opcode in listOf(Opcodes.BIPUSH, Opcodes.SIPUSH) -> operand
        this is LdcInsnNode -> cst as? Int
        else -> null
    }

    private fun AbstractInsnNode.isConstantPush(): Boolean = opcode == Opcodes.ACONST_NULL || intConstant() != null ||
        (this is LdcInsnNode && (cst is String || cst is Long || cst is Float || cst is Double)) ||
        opcode in Opcodes.LCONST_0..Opcodes.DCONST_1

    private fun MethodNode.isPublicStatic(): Boolean =
        access and Opcodes.ACC_STATIC != 0 && access and Opcodes.ACC_PUBLIC != 0

    private fun MethodNode.takesOneMoreParameterThan(host: MethodNode): Boolean {
        val hostArguments = Type.getArgumentTypes(host.desc).toList()
        val arguments = Type.getArgumentTypes(desc).toList()
        return arguments.size == hostArguments.size + 1 &&
            arguments.indices.any { skipped -> arguments.filterIndexed { i, _ -> i != skipped } == hostArguments }
    }

    private class Stream(val nodes: List<AbstractInsnNode>, val labelIndex: Map<LabelNode, Int>)

    private fun streamOf(method: MethodNode): Stream? {
        val nodes = mutableListOf<AbstractInsnNode>()
        val labelIndex = mutableMapOf<LabelNode, Int>()
        for (insn in method.instructions) {
            when {
                insn is LabelNode -> labelIndex[insn] = nodes.size

                insn.opcode < 0 || insn.opcode == Opcodes.NOP -> Unit

                insn is JumpInsnNode && insn.opcode == Opcodes.GOTO && insn.jumpsToNextInstruction() -> Unit

                insn.isInlineMarkerCall() && nodes.lastOrNull()?.intConstant() != null &&
                    !labelIndex.containsValue(nodes.size) -> nodes.removeLast()

                insn.key() == null -> return null

                else -> nodes += insn
            }
        }
        return Stream(nodes, labelIndex)
    }

    /**
     * `InlineMarker.mark(n)`, which kotlinc leaves around a suspension point at each level of inlining. A host that
     * inlines another inline function holds more of them than the function itself, and they do nothing.
     */
    private fun AbstractInsnNode.isInlineMarkerCall(): Boolean =
        this is MethodInsnNode && owner == INLINE_MARKER && name == "mark"

    private fun JumpInsnNode.jumpsToNextInstruction(): Boolean {
        var next = this.next
        while (next != null && next.opcode < 0) {
            if (next === label) return true
            next = next.next
        }
        return false
    }

    /** What two instructions must share to be the same one, apart from the local slot and the jump target. */
    private fun AbstractInsnNode.key(): String? = when (this) {
        is InsnNode -> "I$opcode"
        is IntInsnNode -> "N$opcode,$operand"
        is TypeInsnNode -> "T$opcode,$desc"
        is FieldInsnNode -> "F$opcode,$owner,$name,$desc"
        is MethodInsnNode -> "M$opcode,$owner,$name,$desc,$itf"
        is InvokeDynamicInsnNode -> "Y$name,$desc,$bsm,${bsmArgs.joinToString()}"
        is LdcInsnNode -> "L${cst.javaClass.name}:$cst"
        is JumpInsnNode -> "J$opcode"
        is VarInsnNode -> "V$opcode"
        is IincInsnNode -> "X$incr"
        else -> null
    }

    private fun AbstractInsnNode.slot(): Int? = when (this) {
        is VarInsnNode -> `var`
        is IincInsnNode -> `var`
        else -> null
    }

    private fun isPureDelegation(
        host: MethodNode,
        overload: MethodNode,
        inlined: MethodNode
    ): Boolean {
        val hostStream = streamOf(host) ?: return false
        val inlinedStream = streamOf(inlined) ?: return false
        val hostArguments = Type.getArgumentTypes(host.desc).toList()
        val overloadArguments = Type.getArgumentTypes(overload.desc).toList()
        val extraIndex = overloadArguments.indices.singleOrNull { skipped ->
            overloadArguments.filterIndexed { index, _ -> index != skipped } == hostArguments
        } ?: return false
        return listOfNotNull(inlinedStream.nodes, inlinedStream.nodes.withUnitEpilogue()).any { copy ->
            val prologueLength = hostStream.nodes.size - copy.size
            val slots = slotMapping(host, overload, extraIndex)
            prologueLength > 0 &&
                bindPrologue(hostStream.nodes.take(prologueLength), host, overload, extraIndex, slots) &&
                instructionsMatch(
                    hostStream.nodes.drop(prologueLength),
                    copy,
                    slots,
                    hostStream,
                    inlinedStream,
                    prologueLength,
                ) &&
                tryBlocksMatch(host, inlined, hostStream, inlinedStream, prologueLength)
        }
    }

    /**
     * The copy of an overload that returns `Unit` on its only return, as a host that returns `Unit` itself holds it:
     * the call's `Unit` is dropped and `Unit` returned again. Null for an overload that returns anything else.
     */
    private fun List<AbstractInsnNode>.withUnitEpilogue(): List<AbstractInsnNode>? {
        val returnsUnit = count { it.opcode == Opcodes.ARETURN } == 1 && last().opcode == Opcodes.ARETURN &&
            (getOrNull(size - 2) as? FieldInsnNode)?.key() == UNIT_INSTANCE_KEY
        return if (returnsUnit) {
            dropLast(1) + listOf(
                InsnNode(Opcodes.POP),
                FieldInsnNode(
                    Opcodes.GETSTATIC,
                    UNIT,
                    JvmNames.INSTANCE.toString(),
                    JvmTypes.KOTLIN_UNIT_DESCRIPTOR.toString(),
                ),
                InsnNode(Opcodes.ARETURN),
            )
        } else {
            null
        }
    }

    /**
     * Whether [prologue], the instructions of the host before the copy of the overload, only builds the extra argument
     * and binds the host's arguments to locals of the copy. It may hold nothing but local moves, constants, reified
     * markers with their placeholders, a jump forward within it, and one construction of the extra argument's class, and
     * ends with that construction stored to a local. The locals holding the arguments are recorded in [slots] as the
     * overload's own parameters.
     */
    private fun bindPrologue(
        prologue: List<AbstractInsnNode>,
        method: MethodNode,
        overload: MethodNode,
        extraIndex: Int,
        slots: MutableMap<Int, Int>,
    ): Boolean {
        val extraType = Type.getArgumentTypes(overload.desc)[extraIndex]
        val extraOwner = extraType.takeIf { it.sort == Type.OBJECT }?.internalName ?: return false
        val parameterSlots = slotsOf(method.desc).toSet()
        val constructionIndex = prologue.indexOfFirst { it is MethodInsnNode && it.opcode == Opcodes.INVOKESPECIAL }
        val store = prologue.getOrNull(constructionIndex + 1) as? VarInsnNode ?: return false
        val isBuilt = store.opcode == Opcodes.ASTORE && store.`var` !in parameterSlots &&
            isConstructionOf(prologue, constructionIndex, extraOwner, parameterSlots)
        if (!isBuilt) return false
        for ((load, copy) in prologue.zipWithNext()) {
            if (isCopyOf(load, copy, parameterSlots)) {
                slots.putIfAbsent((copy as VarInsnNode).`var`, slots.getValue((load as VarInsnNode).`var`))
            }
        }
        return slots.putIfAbsent(store.`var`, slotsOf(overload.desc)[extraIndex]) == null
    }

    /**
     * Whether [prologue] is made of the allowed instructions only, constructs [extraOwner] once with the constructor
     * call at [constructionIndex], holds a reified marker, and holds nothing after the store of the built object but
     * moves of arguments.
     */
    private fun isConstructionOf(
        prologue: List<AbstractInsnNode>,
        constructionIndex: Int,
        extraOwner: String,
        parameterSlots: Set<Int>,
    ): Boolean {
        val construction = prologue.getOrNull(constructionIndex) as? MethodInsnNode
        val trailing = prologue.drop(constructionIndex + 2)
        return construction != null && construction.owner == extraOwner && construction.name == INIT &&
            prologue.all { it.isPrologueInstruction(extraOwner, parameterSlots) } &&
            prologue.count { it is TypeInsnNode && it.opcode == Opcodes.NEW } == 1 &&
            prologue.any { it is MethodInsnNode && it.owner == INTRINSICS && it.name == REIFIED_MARKER } &&
            trailing.size % 2 == 0 && trailing.chunked(2).all { (load, copy) -> isCopyOf(load, copy, parameterSlots) }
    }

    /** Whether [load] and [store] move an argument of the host, held in one of [parameterSlots], to another local. */
    private fun isCopyOf(
        load: AbstractInsnNode,
        store: AbstractInsnNode,
        parameterSlots: Set<Int>
    ): Boolean = load is VarInsnNode && store is VarInsnNode && load.`var` in parameterSlots &&
        store.`var` !in parameterSlots && load.opcode in Opcodes.ILOAD..Opcodes.ALOAD &&
        store.opcode - Opcodes.ISTORE == load.opcode - Opcodes.ILOAD

    private fun AbstractInsnNode.isPrologueInstruction(extraOwner: String, parameterSlots: Set<Int>): Boolean =
        when (this) {
            is VarInsnNode -> opcode !in Opcodes.ISTORE..Opcodes.ASTORE || `var` !in parameterSlots
            is InsnNode, is IntInsnNode -> isConstantPush() || opcode == Opcodes.DUP
            is LdcInsnNode -> cst is String || cst is Type
            is TypeInsnNode -> opcode == Opcodes.INSTANCEOF || opcode == Opcodes.CHECKCAST || desc == extraOwner
            is JumpInsnNode -> opcode == Opcodes.GOTO
            is MethodInsnNode -> isPrologueCall(extraOwner)
            else -> false
        }

    private fun MethodInsnNode.isPrologueCall(extraOwner: String): Boolean = when (opcode) {
        Opcodes.INVOKESTATIC ->
            (owner == INTRINSICS && name == REIFIED_MARKER) || (owner == REFLECTION && name == "getOrCreateKotlinClass")

        Opcodes.INVOKESPECIAL -> owner == extraOwner && name == INIT

        else -> false
    }

    /** Where each host parameter sits in the overload, which the host's own locals are then added to. */
    private fun slotMapping(
        host: MethodNode,
        overload: MethodNode,
        extraIndex: Int
    ): MutableMap<Int, Int> {
        val hostSlots = slotsOf(host.desc)
        val overloadSlots = slotsOf(overload.desc)
        val mapping = mutableMapOf<Int, Int>()
        for ((index, slot) in hostSlots.withIndex()) {
            mapping[slot] = overloadSlots[if (index < extraIndex) index else index + 1]
        }
        return mapping
    }

    private fun slotsOf(descriptor: String): List<Int> {
        var next = 0
        return Type.getArgumentTypes(descriptor).map { type -> next.also { next += type.size } }
    }

    private fun instructionsMatch(
        host: List<AbstractInsnNode>,
        inlined: List<AbstractInsnNode>,
        slots: MutableMap<Int, Int>,
        hostStream: Stream,
        inlinedStream: Stream,
        offset: Int,
    ): Boolean {
        val used = slots.values.toMutableSet()
        return host.indices.all { index ->
            val left = host[index]
            val right = inlined[index]
            left.key() == right.key() && slotsAgree(left.slot(), right.slot(), slots, used) &&
                (
                    left !is JumpInsnNode || right !is JumpInsnNode ||
                        hostStream.labelIndex[left.label]?.minus(offset) == inlinedStream.labelIndex[right.label]
                )
        }
    }

    private fun slotsAgree(
        host: Int?,
        inlined: Int?,
        slots: MutableMap<Int, Int>,
        used: MutableSet<Int>
    ): Boolean {
        if (host == null || inlined == null) return host == inlined
        val known = slots[host]
        if (known != null) return known == inlined
        if (!used.add(inlined)) return false
        slots[host] = inlined
        return true
    }

    private fun tryBlocksMatch(
        host: MethodNode,
        inlined: MethodNode,
        hostStream: Stream,
        inlinedStream: Stream,
        offset: Int,
    ): Boolean {
        val (copied, own) = host.tryCatchBlocks.partition { (hostStream.labelIndex[it.start] ?: 0) >= offset }
        val ownStayInside = own.all {
            listOf(it.end, it.handler).all { label -> (hostStream.labelIndex[label] ?: offset) <= offset }
        }
        return ownStayInside && copied.size == inlined.tryCatchBlocks.size &&
            copied.zip(inlined.tryCatchBlocks).all { (left, right) ->
                left.type == right.type &&
                    listOf(left.start, left.end, left.handler).map { hostStream.labelIndex[it]?.minus(offset) } ==
                    listOf(right.start, right.end, right.handler).map { inlinedStream.labelIndex[it] }
            }
    }

    private val INLINE_MARKER = JvmTypes.INLINE_MARKER.toString()
    private val UNIT = JvmTypes.KOTLIN_UNIT.toString()
    private val UNIT_INSTANCE_KEY =
        "F${Opcodes.GETSTATIC},$UNIT,${JvmNames.INSTANCE},${JvmTypes.KOTLIN_UNIT_DESCRIPTOR}"
    private val INIT = CONSTRUCTOR_NAME.toString()
    private val INTRINSICS = JvmTypes.INTRINSICS.toString()
    private const val REFLECTION = "kotlin/jvm/internal/Reflection"
    private val OBJECT = JvmTypes.OBJECT.toString()
    private const val DEFAULT_SUFFIX = "\$default"

    /** The instructions of one default block: load the mask, push the bit, `iand`, `ifeq`, push the constant, store. */
    private const val DEFAULT_BLOCK_LENGTH = 6
    private const val REIFIED_MARKER = "reifiedOperationMarker"
    private val SUSPEND_DESCRIPTOR_TAIL = JvmTypes.SUSPEND_DESCRIPTOR_TAIL
}
