package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NonEmptyString

/**
 * The JVM-correct zero/null dummy for a DROPPED default-argument parameter's [descriptor] — the real value
 * is never read by the real `$default`/marker-mask method it is forwarded into (measured by
 * `DefaultArgumentGroundTruthTest`/`ConstructorDefaultGroundTruthTest`), so any same-shaped value is safe to
 * push. Shared by [DefaultForwarderRuntimeBacking] and [CtorDefaultForwarderRuntimeBacking], which
 * previously each carried their own byte-identical private copy.
 */
internal fun MethodVisitor.pushDummy(descriptor: Descriptor) {
    when (descriptor.toString()) {
        "J" -> visitInsn(Opcode.LCONST_0)
        "F" -> visitInsn(Opcode.FCONST_0)
        "D" -> visitInsn(Opcode.DCONST_0)
        "I", "Z", "B", "S", "C" -> visitInsn(Opcode.ICONST_0)
        else -> visitInsn(Opcode.ACONST_NULL)
    }
}
