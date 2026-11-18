package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Attribute
import org.objectweb.asm.TypePath
import org.objectweb.asm.FieldVisitor as ASMFieldVisitor

open class FieldVisitor(val underlying: ASMFieldVisitor) {
    open fun visitAnnotation(descriptor: Descriptor, visible: Boolean): AnnotationVisitor? =
        underlying.visitAnnotation(descriptor.toString(), visible)?.toKettle()

    open fun visitTypeAnnotation(
        typeRef: Int,
        typePath: TypePath,
        descriptor: Descriptor,
        visible: Boolean,
    ): AnnotationVisitor? =
        underlying.visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)?.toKettle()

    open fun visitAttribute(attribute: Attribute) = underlying.visitAttribute(attribute)

    open fun visitEnd() = underlying.visitEnd()
}

fun ASMFieldVisitor.toKettle(): FieldVisitor = FieldVisitor(this)
