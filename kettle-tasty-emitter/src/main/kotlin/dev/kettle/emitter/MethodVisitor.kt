package dev.kettle.emitter

import dev.kettle.util.Name
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.TypePath

/**
 * Name-based overloads of [MethodVisitor]'s own String-based visit methods, for the instruction- and
 * metadata-visiting calls that carry a JVM name, owner, descriptor or signature.
 */
fun MethodVisitor.visitParameter(name: Name, access: Int) {
    visitParameter(name.toString(), access)
}

fun MethodVisitor.visitAnnotation(descriptor: Name, visible: Boolean): AnnotationVisitor =
    visitAnnotation(descriptor.toString(), visible)

fun MethodVisitor.visitTypeAnnotation(
    typeRef: Int,
    typePath: TypePath?,
    descriptor: Name,
    visible: Boolean,
): AnnotationVisitor = visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)

fun MethodVisitor.visitParameterAnnotation(
    parameter: Int,
    descriptor: Name,
    visible: Boolean,
): AnnotationVisitor = visitParameterAnnotation(parameter, descriptor.toString(), visible)

fun MethodVisitor.visitTypeInsn(opcode: Int, type: Name) {
    visitTypeInsn(opcode, type.toString())
}

fun MethodVisitor.visitFieldInsn(opcode: Int, owner: Name, name: Name, descriptor: Name) {
    visitFieldInsn(opcode, owner.toString(), name.toString(), descriptor.toString())
}

fun MethodVisitor.visitMethodInsn(
    opcode: Int,
    owner: Name,
    name: Name,
    descriptor: Name,
    isInterface: Boolean = opcode == Opcodes.INVOKEINTERFACE,
) {
    visitMethodInsn(opcode, owner.toString(), name.toString(), descriptor.toString(), isInterface)
}

fun MethodVisitor.visitInvokeDynamicInsn(
    name: Name,
    descriptor: Name,
    bootstrapMethodHandle: Handle,
    vararg bootstrapMethodArguments: Any?,
) {
    visitInvokeDynamicInsn(name.toString(), descriptor.toString(), bootstrapMethodHandle, *bootstrapMethodArguments)
}

fun MethodVisitor.visitMultiANewArrayInsn(descriptor: Name, numDimensions: Int) {
    visitMultiANewArrayInsn(descriptor.toString(), numDimensions)
}

fun MethodVisitor.visitInsnAnnotation(
    typeRef: Int,
    typePath: TypePath?,
    descriptor: Name,
    visible: Boolean,
): AnnotationVisitor = visitInsnAnnotation(typeRef, typePath, descriptor.toString(), visible)

fun MethodVisitor.visitTryCatchBlock(start: Label, end: Label, handler: Label, type: Name? = null) {
    visitTryCatchBlock(start, end, handler, type?.toString())
}

fun MethodVisitor.visitTryCatchAnnotation(
    typeRef: Int,
    typePath: TypePath?,
    descriptor: Name,
    visible: Boolean,
): AnnotationVisitor = visitTryCatchAnnotation(typeRef, typePath, descriptor.toString(), visible)

fun MethodVisitor.visitLocalVariable(
    name: Name,
    descriptor: Name,
    signature: String? = null,
    start: Label,
    end: Label,
    index: Int,
) {
    visitLocalVariable(name.toString(), descriptor.toString(), signature, start, end, index)
}

fun MethodVisitor.visitLocalVariableAnnotation(
    typeRef: Int,
    typePath: TypePath?,
    start: List<Label>,
    end: List<Label>,
    index: List<Int>,
    descriptor: Name,
    visible: Boolean,
): AnnotationVisitor = visitLocalVariableAnnotation(
    typeRef,
    typePath,
    start.toTypedArray(),
    end.toTypedArray(),
    index.toIntArray(),
    descriptor.toString(),
    visible,
)
