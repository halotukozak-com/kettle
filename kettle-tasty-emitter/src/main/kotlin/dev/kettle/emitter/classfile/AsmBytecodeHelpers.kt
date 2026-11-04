package dev.kettle.emitter.classfile

import dev.kettle.emitter.MethodVisitor
import dev.kettle.emitter.Opcode
import dev.kettle.emitter.Type
import dev.kettle.util.Name

/** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
internal fun MethodVisitor.emitReturn(returnDescriptor: Name) {
    visitInsn(Type.getType(returnDescriptor).getOpcode(Opcode.IRETURN))
}

/** A JVM method descriptor `(...)ret`, split into its ordered parameter descriptors and its return descriptor. */
internal data class MethodDescriptor(val paramDescriptors: List<Name>, val returnDescriptor: Name)

internal fun splitDescriptor(descriptor: Name): MethodDescriptor {
    val methodType = Type.getMethodType(descriptor)
    return MethodDescriptor(
        methodType.argumentTypes.map { it.descriptor },
        methodType.returnType.descriptor,
    )
}
