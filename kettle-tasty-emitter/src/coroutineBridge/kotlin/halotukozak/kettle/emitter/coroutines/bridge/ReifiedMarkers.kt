package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NonEmptyString
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.IntInsnNode
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/**
 * Prepares a host for the transformer: the markers kotlinc leaves in front of a reified `x is T` become a call of
 * `Class.isInstance` on the class of the `ClassTag` argument of `T`, and the `finally` markers, which only the inliner reads, go.
 * Any other reified operation is refused.
 */
internal class ReifiedMarkers(private val layout: HostLayout, private val evidence: List<String>) {
    fun rewrite(method: MethodNode): MethodNode {
        for (instruction in method.instructions.toArray()) {
            if (instruction !is MethodInsnNode) continue
            when {
                instruction.isMarkerOf(JvmTypes.INLINE_MARKER.toString(), JvmNames.FINALLY_START.toString()) ||
                    instruction.isMarkerOf(JvmTypes.INLINE_MARKER.toString(), JvmNames.FINALLY_END.toString()) ->
                    removeWithConstant(method, instruction)

                instruction.isMarkerOf(
                    JvmTypes.INTRINSICS.toString(),
                    JvmNames.REIFIED_OPERATION_MARKER.toString(),
                ) -> replaceIsCheck(method, instruction)

                instruction.owner == JvmTypes.INTRINSICS.toString() &&
                    instruction.name == JvmNames.NEED_CLASS_REIFICATION.toString() ->
                    refuse("the host reifies a class it instantiates")
            }
        }
        return method
    }

    private fun MethodInsnNode.isMarkerOf(markerOwner: String, markerName: String): Boolean =
        owner == markerOwner && name == markerName

    private fun removeWithConstant(method: MethodNode, call: MethodInsnNode) {
        val constant = call.previousReal() ?: refuse("a marker call has no operand")
        method.instructions.remove(constant)
        method.instructions.remove(call)
    }

    private fun replaceIsCheck(method: MethodNode, marker: MethodInsnNode) {
        val name = marker.previousReal() as? LdcInsnNode ?: refuse("a reified marker names no type parameter")
        val operation = name.previousReal()?.operationCode() ?: refuse("a reified marker has no operation")
        val check = marker.nextReal() as? TypeInsnNode
        if (operation != IS_OPERATION || check?.opcode != Opcodes.INSTANCEOF) {
            refuse("the reified operation $operation is not a plain is-check")
        }
        val typeName = name.cst as? String ?: refuse("a reified marker names no type parameter")
        if (typeName.endsWith(NULLABLE_SUFFIX)) refuse("the reified operation $operation is applied to a nullable type")
        val index = evidence.indexOf(typeName)
        if (index < 0) refuse("the type parameter $typeName is not one of the reified parameters")
        val instructions = method.instructions
        instructions.insertBefore(check, VarInsnNode(Opcodes.ALOAD, layout.evidenceSlot(index)))
        for (call in boxedClassCalls()) instructions.insertBefore(check, call)
        instructions.insertBefore(check, InsnNode(Opcodes.SWAP))
        instructions
            .insertBefore(
                check,
                classCall(
                    Opcodes.INVOKEVIRTUAL,
                    JvmTypes.CLASS,
                    JvmNames.IS_INSTANCE,
                    JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR,
                ),
            )
        for (obsolete in listOf(check, marker, name, name.previousReal())) {
            obsolete?.let(method.instructions::remove)
        }
    }

    /** `tag.runtimeClass()`, widened to the box of a primitive class, which is what `isInstance` can test a value against. */
    private fun boxedClassCalls(): List<MethodInsnNode> = listOf(
        MethodInsnNode(
            Opcodes.INVOKEINTERFACE,
            JvmTypes.SCALA_CLASS_TAG.toString(),
            JvmNames.RUNTIME_CLASS.toString(),
            JvmNames.NO_ARG_CLASS_DESCRIPTOR.toString(),
            true,
        ),
        classCall(
            Opcodes.INVOKESTATIC,
            JvmTypes.METHOD_TYPE,
            JvmNames.METHOD_TYPE_FACTORY,
            JvmNames.CLASS_TO_METHOD_TYPE_DESCRIPTOR,
        ),
        classCall(Opcodes.INVOKEVIRTUAL, JvmTypes.METHOD_TYPE, JvmNames.WRAP, JvmNames.NO_ARG_METHOD_TYPE_DESCRIPTOR),
        classCall(
            Opcodes.INVOKEVIRTUAL,
            JvmTypes.METHOD_TYPE,
            JvmNames.RETURN_TYPE,
            JvmNames.NO_ARG_CLASS_DESCRIPTOR,
        ),
    )

    private fun classCall(
        opcode: Int,
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor
    ) = MethodInsnNode(opcode, owner.toString(), name.toString(), descriptor.toString(), false)

    private fun AbstractInsnNode.operationCode(): Int? = when {
        this is InsnNode && opcode in Opcodes.ICONST_M1..Opcodes.ICONST_5 -> opcode - Opcodes.ICONST_0
        this is IntInsnNode && opcode == Opcodes.BIPUSH -> operand
        else -> null
    }

    private fun AbstractInsnNode.previousReal(): AbstractInsnNode? =
        generateSequence(previous) { it.previous }.firstOrNull { it.opcode >= 0 }

    private fun AbstractInsnNode.nextReal(): AbstractInsnNode? =
        generateSequence(next) { it.next }.firstOrNull { it.opcode >= 0 }

    private companion object {
        const val IS_OPERATION = 3
        const val NULLABLE_SUFFIX = "?"
    }
}
