package dev.kettle.emitter.classfile

import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * The JVM-correct zero/null dummy for a DROPPED default-argument parameter's [descriptor] — the real value
 * is never read by the real `$default`/marker-mask method it is forwarded into (measured by
 * `DefaultArgumentGroundTruthTest`/`ConstructorDefaultGroundTruthTest`), so any same-shaped value is safe to
 * push. Shared by [DefaultForwarderRuntimeBacking] and [CtorDefaultForwarderRuntimeBacking], which
 * previously each carried their own byte-identical private copy.
 */
internal fun MethodVisitor.pushDummy(descriptor: String) {
    when (descriptor) {
        "J" -> visitInsn(Opcodes.LCONST_0)
        "F" -> visitInsn(Opcodes.FCONST_0)
        "D" -> visitInsn(Opcodes.DCONST_0)
        "I", "Z", "B", "S", "C" -> visitInsn(Opcodes.ICONST_0)
        else -> visitInsn(Opcodes.ACONST_NULL)
    }
}
