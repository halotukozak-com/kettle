package dev.kettle.emitter.classfile

import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
internal fun MethodVisitor.emitReturn(returnDescriptor: String) {
    visitInsn(Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN))
}

/** Splits a JVM method descriptor `(...)ret` into its ordered parameter descriptors and its return descriptor. */
internal fun splitDescriptor(descriptor: String): Pair<List<String>, String> {
    val methodType = Type.getMethodType(descriptor)
    return methodType.argumentTypes.map { it.descriptor } to methodType.returnType.descriptor
}
