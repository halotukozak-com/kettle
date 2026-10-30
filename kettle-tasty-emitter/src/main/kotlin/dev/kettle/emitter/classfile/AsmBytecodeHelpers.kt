package dev.kettle.emitter.classfile

import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
internal fun MethodVisitor.emitReturn(returnDescriptor: String) {
    visitInsn(Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN))
}

/** A JVM method descriptor `(...)ret`, split into its ordered parameter descriptors and its return descriptor. */
internal data class MethodDescriptor(val paramDescriptors: List<String>, val returnDescriptor: String)

internal fun splitDescriptor(descriptor: String): MethodDescriptor {
    val methodType = Type.getMethodType(descriptor)
    return MethodDescriptor(methodType.argumentTypes.map { it.descriptor }, methodType.returnType.descriptor)
}
