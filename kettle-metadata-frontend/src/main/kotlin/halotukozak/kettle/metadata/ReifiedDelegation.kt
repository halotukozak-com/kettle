package halotukozak.kettle.metadata

import halotukozak.kettle.util.Descriptor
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
        val overload = node.methods
            .filter { it.name == host.name && it.isPublicStatic() && it.desc != host.desc }
            .singleOrNull { it.takesOneMoreParameterThan(host) } ?: return null
        val inlined = node.methods.singleOrNull { it.name == "${host.name}\$\$forInline" && it.desc == overload.desc }
            ?: return null
        return if (isPureDelegation(host, overload, inlined)) Descriptor(overload.desc) else null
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
                insn.key() == null -> return null
                else -> nodes += insn
            }
        }
        return Stream(nodes, labelIndex)
    }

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
        val slots = slotMapping(host, overload, extraIndex)
        val prologueLength = matchPrologue(hostStream.nodes, host, overload, extraIndex, slots) ?: return false
        val rest = hostStream.nodes.drop(prologueLength)
        return rest.size == inlinedStream.nodes.size &&
            instructionsMatch(rest, inlinedStream.nodes, slots, hostStream, inlinedStream, prologueLength) &&
            tryBlocksMatch(host, inlined, hostStream, inlinedStream, prologueLength)
    }

    /**
     * The length of the instructions of [host] before the copy of the overload, or null when they are anything else.
     * They are an optional inline-site marker, then one binding for each argument of the call in order: a plain
     * parameter may be copied to a local of the copy (`aload p; astore t`), and the extra argument is built (`new C`,
     * `dup`, the reified markers with their placeholders and constants, `C.<init>`, `astore`). The locals that hold the
     * arguments are recorded in [slots] as the overload's own parameters.
     */
    private fun matchPrologue(
        host: List<AbstractInsnNode>,
        method: MethodNode,
        overload: MethodNode,
        extraIndex: Int,
        slots: MutableMap<Int, Int>,
    ): Int? {
        val hostSlots = slotsOf(method.desc)
        val overloadSlots = slotsOf(overload.desc)
        var index = if (host.getOrNull(0)?.opcode == Opcodes.ICONST_0 &&
            host.getOrNull(1)?.opcode == Opcodes.ISTORE
        ) {
            2
        } else {
            0
        }
        for (argument in 0 until overloadSlots.size - 1) {
            if (argument == extraIndex) {
                val constructed = Type.getArgumentTypes(overload.desc)[argument].descriptor
                val built = constructionOf(host, index, constructed) ?: return null
                slots[built.second] = overloadSlots[argument]
                index = built.first
            } else {
                val load = host.getOrNull(index) as? VarInsnNode
                val store = host.getOrNull(index + 1) as? VarInsnNode
                val copied = load != null && store != null &&
                    load.opcode in Opcodes.ILOAD..Opcodes.ALOAD &&
                    store.opcode - Opcodes.ISTORE == load.opcode - Opcodes.ILOAD &&
                    load.`var` == hostSlots[if (argument < extraIndex) argument else argument - 1]
                if (copied) {
                    slots[store.`var`] = overloadSlots[argument]
                    index += 2
                }
            }
        }
        return index
    }

    /** The index after the construction at [start] of an object of [constructed], and the local it is stored to. */
    private fun constructionOf(
        host: List<AbstractInsnNode>,
        start: Int,
        constructed: String
    ): Pair<Int, Int>? {
        val new = host.getOrNull(start) as? TypeInsnNode
        val opens = new != null && new.opcode == Opcodes.NEW && "L${new.desc};" == constructed &&
            host.getOrNull(start + 1)?.opcode == Opcodes.DUP
        if (!opens) return null
        var markers = 0
        for (index in start + 2 until host.size) {
            val insn = host[index]
            if (insn is MethodInsnNode && insn.opcode == Opcodes.INVOKESPECIAL) {
                return closingOf(host, index, markers)
            }
            if (insn is MethodInsnNode && insn.owner == INTRINSICS && insn.name == REIFIED_MARKER) {
                markers++
            } else if (!insn.isConstructionOperand()) {
                return null
            }
        }
        return null
    }

    /** The index after the constructor call at [index] and its store, when it closes a construction with markers. */
    private fun closingOf(
        host: List<AbstractInsnNode>,
        index: Int,
        markers: Int
    ): Pair<Int, Int>? {
        val store = host.getOrNull(index + 1) as? VarInsnNode
        val isConstructor = (host[index] as? MethodInsnNode)?.name == "<init>"
        return if (isConstructor && store?.opcode == Opcodes.ASTORE && markers > 0) index + 2 to store.`var` else null
    }

    /** What may stand between `new C; dup` and `C.<init>` apart from the markers: their placeholders and constants. */
    private fun AbstractInsnNode.isConstructionOperand(): Boolean = when (this) {
        is MethodInsnNode -> opcode == Opcodes.INVOKESTATIC && owner == REFLECTION && name == "getOrCreateKotlinClass"
        is LdcInsnNode -> cst is String || cst is Type
        is IntInsnNode -> opcode == Opcodes.BIPUSH || opcode == Opcodes.SIPUSH
        else -> opcode in Opcodes.ICONST_M1..Opcodes.ICONST_5 || opcode == Opcodes.ACONST_NULL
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
    ): Boolean = host.tryCatchBlocks.size == inlined.tryCatchBlocks.size &&
        host.tryCatchBlocks.zip(inlined.tryCatchBlocks).all { (left, right) ->
            left.type == right.type &&
                listOf(left.start, left.end, left.handler).map { hostStream.labelIndex[it]?.minus(offset) } ==
                listOf(right.start, right.end, right.handler).map { inlinedStream.labelIndex[it] }
        }

    private const val INTRINSICS = "kotlin/jvm/internal/Intrinsics"
    private const val REFLECTION = "kotlin/jvm/internal/Reflection"
    private const val OBJECT = "java/lang/Object"
    private const val DEFAULT_SUFFIX = "\$default"

    /** The instructions of one default block: load the mask, push the bit, `iand`, `ifeq`, push the constant, store. */
    private const val DEFAULT_BLOCK_LENGTH = 6
    private const val REIFIED_MARKER = "reifiedOperationMarker"
    private const val SUSPEND_DESCRIPTOR_TAIL = "Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
}
