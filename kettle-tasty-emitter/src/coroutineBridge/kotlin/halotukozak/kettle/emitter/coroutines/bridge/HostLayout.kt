package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmTypes
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.IincInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/**
 * The parameter slots of a suspend host and of the method made from it. The host takes its arguments, then its
 * continuation; the made method takes the continuation before the evidence of each reified type, while kotlinc's
 * transformer wants the continuation last. [shifted] and [fromTransformer] translate between the two arrangements.
 */
internal class HostLayout(
    host: MethodNode,
    private val evidence: List<ReifiedEvidence>,
    receiver: String? = null,
) {
    val evidenceCount: Int = evidence.size

    /** Whether the made method is static: the host is, or it is an instance method of [receiver], another class, which the made method takes as its first argument. */
    val isStatic: Boolean = receiver != null || host.access and Opcodes.ACC_STATIC != 0
    val arguments: List<Type> =
        listOfNotNull(receiver?.let(Type::getObjectType)) + Type.getArgumentTypes(host.desc).dropLast(1)
    val returnType: Type = Type.getReturnType(host.desc)

    private val continuationType: Type = Type.getObjectType(JvmTypes.CONTINUATION.toString())
    private val lastArgument: Type = Type.getArgumentTypes(host.desc).lastOrNull() ?: Type.VOID_TYPE

    val continuationSlot: Int = (if (isStatic) 0 else 1) + arguments.sumOf { it.size }
    val movesReceiver: Boolean = receiver != null

    val transformerDescriptor: String =
        Type.getMethodDescriptor(returnType, *arguments.toTypedArray(), *evidenceTypes(), continuationType)
    val descriptor: String =
        Type.getMethodDescriptor(returnType, *arguments.toTypedArray(), continuationType, *evidenceTypes())

    init {
        if (lastArgument != continuationType) refuse("the host does not take a continuation as its last parameter")
    }

    private fun evidenceTypes(): Array<Type> = Array(evidenceCount) { Type.getObjectType(evidence[it].type.toString()) }

    /** The slot of the evidence of the [index]th reified type in the arrangement the transformer sees. */
    fun evidenceSlot(index: Int): Int = continuationSlot + index

    /** A copy of [host] that takes the `ClassTag` arguments before its continuation, every local after them moved up. */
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
        renumber(copy) { slot -> if (slot >= continuationSlot) slot + evidenceCount else slot }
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

    /** The slots of a method the transformer made, moved back to the arrangement with the continuation first. */
    fun fromTransformer(method: MethodNode) {
        val transformerContinuation = continuationSlot + evidenceCount
        renumber(method) { slot ->
            when (slot) {
                transformerContinuation -> continuationSlot
                in continuationSlot..<transformerContinuation -> slot + 1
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
