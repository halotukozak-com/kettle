package dev.kettle.emitter

import dev.kettle.util.Name
import org.objectweb.asm.Attribute
import org.objectweb.asm.TypePath
import org.objectweb.asm.FieldVisitor as ASMFieldVisitor

open class FieldVisitor(val underlying: ASMFieldVisitor) {
    open fun visitAnnotation(descriptor: Name, visible: Boolean): AnnotationVisitor? =
        underlying.visitAnnotation(descriptor.toString(), visible)?.toKettle()

    open fun visitTypeAnnotation(
        typeRef: Int,
        typePath: TypePath,
        descriptor: Name,
        visible: Boolean,
    ): AnnotationVisitor? =
        underlying.visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)?.toKettle()

    open fun visitAttribute(attribute: Attribute) = underlying.visitAttribute(attribute)

    open fun visitEnd() = underlying.visitEnd()
}
