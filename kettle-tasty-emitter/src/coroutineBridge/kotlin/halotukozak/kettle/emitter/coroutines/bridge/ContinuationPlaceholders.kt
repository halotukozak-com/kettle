package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnList
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/**
 * kotlinc brackets the call of a suspending function value inside an inline function only with a fake-continuation
 * marker (`iconst_3; InlineMarker.mark(3)`) and a null where the continuation goes, because the inliner turns it into a
 * suspension point when the body lands in a suspend caller. The host here is that caller, so the call gets the
 * before-suspend and after-suspend markers of a suspension point and the host's own continuation.
 */
internal object ContinuationPlaceholders {
    private const val FAKE_CONTINUATION = 3
    private const val BEFORE_SUSPEND = 0
    private const val AFTER_SUSPEND = 1

    fun fill(method: MethodNode, continuationSlot: Int) {
        for (call in method.instructions.toArray()) {
            if (call is MethodInsnNode && call.opcode == Opcodes.INVOKEINTERFACE && isFunctionValueCall(call)) {
                fillBefore(method, call, continuationSlot)
            }
        }
    }

    private fun isFunctionValueCall(call: MethodInsnNode): Boolean =
        call.owner.startsWith(JvmTypes.FUNCTION_VALUE_PREFIX) && !call.desc.endsWith(JvmTypes.SUSPEND_DESCRIPTOR_TAIL)

    private fun fillBefore(
        method: MethodNode,
        call: MethodInsnNode,
        continuationSlot: Int
    ) {
        val placeholder = call.previousReal()
        val mark = placeholder?.previousReal()
        val kind = mark?.previousReal()
        if (placeholder?.opcode != Opcodes.ACONST_NULL || !mark.isMark() || !kind.isConstant(FAKE_CONTINUATION)) return
        val instructions = method.instructions
        instructions.remove(kind)
        instructions.remove(mark)
        instructions.set(placeholder, VarInsnNode(Opcodes.ALOAD, continuationSlot))
        val before = instructions.insertAfter(call.previousReal(), InsnNode(Opcodes.ICONST_0 + BEFORE_SUSPEND))
        instructions.insert(before, markCall())
        instructions.insert(call, InsnNode(Opcodes.ICONST_0 + AFTER_SUSPEND))
        instructions.insert(call.next, markCall())
    }

    private fun InsnList.insertAfter(node: AbstractInsnNode?, inserted: AbstractInsnNode): AbstractInsnNode {
        insert(node, inserted)
        return inserted
    }

    private fun markCall(): MethodInsnNode = MethodInsnNode(
        Opcodes.INVOKESTATIC,
        JvmTypes.INLINE_MARKER.toString(),
        JvmNames.INLINE_MARK.toString(),
        JvmNames.INT_TO_VOID_DESCRIPTOR.toString(),
        false,
    )

    private fun AbstractInsnNode?.isMark(): Boolean =
        this is MethodInsnNode && owner == JvmTypes.INLINE_MARKER.toString() && name == JvmNames.INLINE_MARK.toString()

    private fun AbstractInsnNode?.isConstant(value: Int): Boolean = this?.opcode == Opcodes.ICONST_0 + value

    private fun AbstractInsnNode.previousReal(): AbstractInsnNode? =
        generateSequence(previous) { it.previous }.firstOrNull { it.opcode >= 0 }
}
