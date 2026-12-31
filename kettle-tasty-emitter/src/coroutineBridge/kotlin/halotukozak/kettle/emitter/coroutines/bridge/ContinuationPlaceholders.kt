package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmTypes
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/**
 * kotlinc compiles a suspend call of an inline suspend function with `aconst_null` where the call takes its
 * continuation, and `iconst_0; InlineMarker.mark(0)` after it: the inliner fills the continuation in when the body
 * lands in a suspend caller. The host here is that caller, so the placeholder becomes the host's own continuation.
 */
internal object ContinuationPlaceholders {
    private const val BEFORE_SUSPEND = "mark"

    fun fill(method: MethodNode, continuationSlot: Int) {
        for (call in method.instructions.toArray()) {
            if (call !is MethodInsnNode || call.owner != JvmTypes.INLINE_MARKER.toString() || call.name != BEFORE_SUSPEND) {
                continue
            }
            val flag = call.previousReal()
            val argument = flag?.previousReal()
            if (flag?.opcode == Opcodes.ICONST_0 && argument?.opcode == Opcodes.ACONST_NULL) {
                method.instructions.set(argument, VarInsnNode(Opcodes.ALOAD, continuationSlot))
            }
        }
    }

    private fun AbstractInsnNode.previousReal(): AbstractInsnNode? =
        generateSequence(previous) { it.previous }.firstOrNull { it.opcode >= 0 }
}
