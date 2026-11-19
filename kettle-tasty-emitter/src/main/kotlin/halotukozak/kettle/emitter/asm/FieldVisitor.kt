package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Attribute
import org.objectweb.asm.TypePath
import org.objectweb.asm.FieldVisitor as ASMFieldVisitor

internal open class FieldVisitor(internal val underlying: ASMFieldVisitor) {
    internal open fun visitAnnotation(descriptor: Descriptor, visible: Boolean): AnnotationVisitor? =
        underlying.visitAnnotation(descriptor.toString(), visible)?.toKettle()

    internal open fun visitTypeAnnotation(
        typeRef: Int,
        typePath: TypePath,
        descriptor: Descriptor,
        visible: Boolean,
    ): AnnotationVisitor? =
        underlying.visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)?.toKettle()

    internal open fun visitAttribute(attribute: Attribute) = underlying.visitAttribute(attribute)

    internal open fun visitEnd() = underlying.visitEnd()
}

internal fun ASMFieldVisitor.toKettle(): FieldVisitor = FieldVisitor(this)
