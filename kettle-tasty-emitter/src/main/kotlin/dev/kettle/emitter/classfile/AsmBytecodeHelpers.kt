package dev.kettle.emitter.classfile

import dev.kettle.util.Name
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
internal fun MethodVisitor.emitReturn(returnDescriptor: String) {
    visitInsn(Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN))
}

/** [Name]-based overload of [Type]'s own String-based `getMethodType`. */
companion fun Type.getMethodType(name: Name): Type = Type.getMethodType(name.toString())

/** A JVM method descriptor `(...)ret`, split into its ordered parameter descriptors and its return descriptor. */
internal data class MethodDescriptor(val paramDescriptors: List<String>, val returnDescriptor: String)

internal fun splitDescriptor(descriptor: Name): MethodDescriptor {
    val methodType = Type.getMethodType(descriptor)
    return MethodDescriptor(methodType.argumentTypes.map { it.descriptor }, methodType.returnType.descriptor)
}
