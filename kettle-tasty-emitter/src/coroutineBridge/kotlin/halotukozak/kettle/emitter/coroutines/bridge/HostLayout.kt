package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmTypes
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.IincInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/**
 * The parameter slots of a suspend host and of the method made from it. The host takes its arguments, its continuation,
 * then the [trailing] parameters of a `$default` bridge (its mask and marker). kotlinc's transformer wants the
 * continuation last, after the evidence of each reified type; the made method keeps the host's order with the evidence
 * before the trailing parameters. [shifted] and [fromTransformer] translate between the arrangements.
 */
internal class HostLayout(
    host: MethodNode,
    private val evidence: List<ReifiedEvidence>,
    receiver: String? = null,
    trailingCount: Int = 0,
) {
    val evidenceCount: Int = evidence.size

    /**
     * Whether the made method is static: the host is, or it is an instance method of [receiver], another class,
     * which the made method takes as its first argument.
     */
    val isStatic: Boolean = receiver != null || host.access and Opcodes.ACC_STATIC != 0

    private val hostArguments: List<Type> = Type.getArgumentTypes(host.desc).toList()
    private val continuationIndex: Int = hostArguments.size - 1 - trailingCount

    val arguments: List<Type> =
        listOfNotNull(receiver?.let(Type::getObjectType)) + hostArguments.take(maxOf(continuationIndex, 0))
    val trailing: List<Type> = hostArguments.drop(continuationIndex + 1)
    val returnType: Type = Type.getReturnType(host.desc)

    private val continuationType: Type = Type.getObjectType(JvmTypes.CONTINUATION.toString())

    private val argumentSlots: Int = (if (isStatic) 0 else 1) + arguments.sumOf { it.size }
    private val trailingSlots: Int = trailing.sumOf { it.size }

    val transformerDescriptor: String = Type.getMethodDescriptor(
        returnType,
        *arguments.toTypedArray(),
        *trailing.toTypedArray(),
        *evidenceTypes(),
        continuationType,
    )
    val descriptor: String = Type.getMethodDescriptor(
        returnType,
        *arguments.toTypedArray(),
        continuationType,
        *evidenceTypes(),
        *trailing.toTypedArray(),
    )

    /** The slot of the continuation in the arrangement the transformer sees, which is the last parameter. */
    val transformerContinuationSlot: Int = argumentSlots + trailingSlots + evidenceCount

    init {
        if (continuationIndex < 0 || hostArguments[continuationIndex] != continuationType) {
            refuse("the host does not take a continuation after its arguments")
        }
    }

    private fun evidenceTypes(): Array<Type> = Array(evidenceCount) { Type.getObjectType(evidence[it].type.toString()) }

    /** The slot of the evidence of the [index]th reified type in the arrangement the transformer sees. */
    fun evidenceSlot(index: Int): Int = argumentSlots + trailingSlots + index

    /** A copy of [host] arranged the way the transformer wants its parameters: the evidence and the continuation last. */
    fun shifted(host: MethodNode): MethodNode {
        val copy = MethodNode(
            if (isStatic) host.access or Opcodes.ACC_STATIC else host.access,
            host.name,
            transformerDescriptor,
            null,
            null,
        )
        host.accept(copy)
        copy.desc = transformerDescriptor
        copy.signature = null
        val hostContinuation = argumentSlots
        renumber(copy) { slot ->
            when {
                slot < hostContinuation -> slot
                slot == hostContinuation -> transformerContinuationSlot
                slot <= hostContinuation + trailingSlots -> slot - 1
                else -> slot + evidenceCount
            }
        }
        copy.maxLocals += evidenceCount
        return copy
    }

    /** [method], a host with only tail-call suspensions, arranged like a method the transformer made. */
    fun withoutStateMachine(method: MethodNode): MethodNode {
        for (instruction in method.instructions.toArray()) {
            if (instruction is MethodInsnNode && instruction.isMark()) {
                val constant = generateSequence(instruction.previous) { it.previous }.firstOrNull { it.opcode >= 0 }
                if (constant != null) method.instructions.remove(constant)
                method.instructions.remove(instruction)
            }
        }
        fromTransformer(method)
        method.desc = descriptor
        method.access = (method.access and Opcodes.ACC_STATIC) or Opcodes.ACC_PUBLIC or Opcodes.ACC_SYNTHETIC
        return method
    }

    private fun MethodInsnNode.isMark(): Boolean = owner == JvmTypes.INLINE_MARKER.toString() && name == MARK

    /** The slots of a method the transformer made, moved back to the arrangement of the made method. */
    fun fromTransformer(method: MethodNode) {
        val trailingEnd = argumentSlots + trailingSlots
        renumber(method) { slot ->
            when {
                slot < argumentSlots -> slot
                slot < trailingEnd -> slot + 1 + evidenceCount
                slot < transformerContinuationSlot -> slot - trailingSlots + 1
                slot == transformerContinuationSlot -> argumentSlots
                else -> slot
            }
        }
    }

    private fun renumber(method: MethodNode, transform: (Int) -> Int) {
        for (instruction in method.instructions) {
            if (instruction is VarInsnNode) instruction.`var` = transform(instruction.`var`)
            if (instruction is IincInsnNode) instruction.`var` = transform(instruction.`var`)
        }
        method.localVariables?.forEach { it.index = transform(it.index) }
    }

    private companion object {
        const val MARK = "mark"
    }
}
