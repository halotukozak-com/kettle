package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * The instructions that stand in for a reified operation once its type is a `Class` held by the caller:
 * [loadBoxed] pushes the boxed class of the type parameter, the value to test or cast is already on the stack.
 */
internal object ReifiedMarkerOps {
    const val AS_KIND = 1
    const val IS_KIND = 3
    const val CLASS_LITERAL_KIND = 4

    val INTRINSICS = JvmInternalName("kotlin/jvm/internal/Intrinsics")
    val MARKER = NES("reifiedOperationMarker")
    val NEED_CLASS_REIFICATION = NES("needClassReification")
    val OBJECT = JvmInternalName("java/lang/Object")
    val CLASS = JvmInternalName("java/lang/Class")
    val CLASS_DESCRIPTOR = Descriptor("Ljava/lang/Class;")
    val STRING_CONCAT_FACTORY = JvmInternalName("java/lang/invoke/StringConcatFactory")

    fun MethodVisitor.isCheck(loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        visitInsn(Opcode.SWAP)
        visitMethodInsn(Opcode.INVOKEVIRTUAL, CLASS, NES("isInstance"), Descriptor("(Ljava/lang/Object;)Z"), false)
    }

    /** `Class.cast`, then a `checkcast` to [bound] (a bounded type parameter) so later bytecode keeps its static type. */
    fun MethodVisitor.cast(bound: JvmInternalName, loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        visitInsn(Opcode.SWAP)
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            CLASS,
            NES("cast"),
            Descriptor("(Ljava/lang/Object;)Ljava/lang/Object;"),
            false,
        )
        if (bound != OBJECT) visitTypeInsn(Opcode.CHECKCAST, bound)
    }

    /**
     * The reified parameter a marker names: an as-cast to `T?` names `T?` and `Class.cast` already lets null
     * through, so only the as-cast accepts the nullable spelling. `-1` when the name is not a reified parameter.
     */
    fun indexOfMarkerParameter(
        reified: List<NonEmptyString>,
        name: String,
        kind: Int
    ): Int {
        val plain = if (kind == AS_KIND) name.removeSuffix("?") else name
        return reified.indexOf(NES(plain))
    }
}
