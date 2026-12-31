package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnList
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.IntInsnNode
import org.jetbrains.org.objectweb.asm.tree.LdcInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode

/**
 * Prepares a host for the transformer: each marker kotlinc leaves in front of a reified operation, and the placeholder
 * after it, become the code of [EvidenceCode] for the evidence of the type parameter the marker names, and the `finally`
 * markers, which only the inliner reads, go. An operation the evidence cannot stand in for is refused.
 */
internal class ReifiedMarkers(private val layout: HostLayout, private val evidence: List<ReifiedEvidence>) {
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
                ) -> replaceOperation(method, instruction)

                instruction.isMarkerOf(
                    JvmTypes.INTRINSICS.toString(),
                    JvmNames.NEED_CLASS_REIFICATION.toString(),
                ) -> method.instructions.remove(instruction)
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

    /** The type parameter a marker names, and the operation it asks for: `[T` is `Array<T>`, a trailing `?` is `T?`. */
    private class Operation(val kind: Int, name: String) {
        val rank: Int = if (kind == CLASS_LITERAL) name.takeWhile { it == '[' }.length else 0
        private val element = name.drop(rank)
        val nullable: Boolean = kind in NULLABLE_KINDS && element.endsWith(NULLABLE_SUFFIX)
        val parameter: String = if (kind in NULLABLE_KINDS) element.removeSuffix(NULLABLE_SUFFIX) else element
    }

    private fun replaceOperation(method: MethodNode, marker: MethodInsnNode) {
        val name = marker.previousReal() as? LdcInsnNode ?: refuse("a reified marker names no type parameter")
        val kindConstant = name.previousReal() ?: refuse("a reified marker has no operation")
        val operation = Operation(
            kindConstant.operationCode() ?: refuse("a reified marker has no operation"),
            name.cst as? String ?: refuse("a reified marker names no type parameter"),
        )
        val index = evidence.indexOfFirst { it.name == operation.parameter }
        if (index < 0) refuse("the type parameter ${operation.parameter} is not one of the reified parameters")
        val placeholder = marker.nextReal() ?: refuse("a reified marker is followed by no operation")
        val code = EvidenceCode(evidence[index], layout.evidenceSlot(index))
        val instructions = method.instructions
        val replaced = mutableListOf(kindConstant, name, marker, placeholder)
        val replacement = replacementOf(operation, evidence[index], code, placeholder, replaced)
        instructions.insertBefore(placeholder, replacement)
        replaced.forEach(instructions::remove)
    }

    private fun replacementOf(
        operation: Operation,
        evidence: ReifiedEvidence,
        code: EvidenceCode,
        placeholder: AbstractInsnNode,
        replaced: MutableList<AbstractInsnNode>,
    ): InsnList = when (operation.kind) {
        IS -> isCheckOf(operation, evidence, code, placeholder, replaced)

        AS -> code.cast(typeOperand(placeholder, Opcodes.CHECKCAST))

        SAFE_AS -> code.safeCast(typeOperand(placeholder, Opcodes.CHECKCAST))

        NEW_ARRAY -> code.newArray(typeOperand(placeholder, Opcodes.ANEWARRAY))

        CLASS_LITERAL -> {
            val literal = (placeholder as? LdcInsnNode)?.cst as? Type
            if (literal?.sort != Type.OBJECT) refuse("a class literal marker is not followed by a class constant")
            code.classLiteral(operation.rank)
        }

        TYPE_OF -> {
            if (placeholder.opcode != Opcodes.ACONST_NULL) refuse("a typeOf marker is not followed by its placeholder")
            if (evidence.isKType) code.typeOf(operation.nullable) else code.typeOfClass(operation.nullable)
        }

        ENUM -> enumOperationOf(code, placeholder, replaced)

        else -> refuse("the reified operation kind ${operation.kind} is not one the evidence can stand in for")
    }

    /** `enumValueOf` reads the class where the marker leaves `aconst_null`, `enumValues` an empty array of the bound. */
    private fun enumOperationOf(
        code: EvidenceCode,
        placeholder: AbstractInsnNode,
        replaced: MutableList<AbstractInsnNode>,
    ): InsnList {
        if (placeholder.opcode == Opcodes.ACONST_NULL) return code.enumClass()
        val array = placeholder.nextReal()
        if (placeholder.opcode != Opcodes.ICONST_0 || array == null || array.opcode != Opcodes.ANEWARRAY) {
            refuse("an enum marker is followed by neither a class placeholder nor an empty array")
        }
        replaced += array
        return code.enumConstants((array as TypeInsnNode).desc)
    }

    private fun isCheckOf(
        operation: Operation,
        evidence: ReifiedEvidence,
        code: EvidenceCode,
        placeholder: AbstractInsnNode,
        replaced: MutableList<AbstractInsnNode>,
    ): InsnList {
        val _ = typeOperand(placeholder, Opcodes.INSTANCEOF)
        val operand = replaced.first().previousReal()
        if (evidence.isKType && !operation.nullable && operand?.opcode == Opcodes.ACONST_NULL) {
            replaced += operand
            return code.admitsNull()
        }
        return code.isCheck(operation.nullable)
    }

    private fun typeOperand(placeholder: AbstractInsnNode, opcode: Int): String {
        val instruction = placeholder as? TypeInsnNode
        if (instruction == null || instruction.opcode != opcode) {
            refuse("a reified marker is not followed by the operation it stands for")
        }
        return instruction.desc
    }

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
        const val NEW_ARRAY = 0
        const val AS = 1
        const val SAFE_AS = 2
        const val IS = 3
        const val CLASS_LITERAL = 4
        const val ENUM = 5
        const val TYPE_OF = 6
        val NULLABLE_KINDS = setOf(NEW_ARRAY, AS, SAFE_AS, IS, CLASS_LITERAL, TYPE_OF)
        const val NULLABLE_SUFFIX = "?"
    }
}
