package dev.kettle.emitter.classfile

import dev.kettle.emitter.asm.MethodVisitor
import dev.kettle.emitter.asm.Opcode
import dev.kettle.emitter.asm.Type
import dev.kettle.util.NonEmptyString

/** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
internal fun MethodVisitor.emitReturn(returnDescriptor: NonEmptyString) {
    visitInsn(Type.getType(returnDescriptor).getOpcode(Opcode.IRETURN))
}

/** A JVM method descriptor `(...)ret`, split into its ordered parameter descriptors and its return descriptor. */
internal data class MethodDescriptor(val paramDescriptors: List<NonEmptyString>, val returnDescriptor: NonEmptyString)

internal fun splitDescriptor(descriptor: NonEmptyString): MethodDescriptor {
    val methodType = Type.getMethodType(descriptor)
    return MethodDescriptor(
        methodType.argumentTypes.map { it.descriptor },
        methodType.returnType.descriptor,
    )
}
