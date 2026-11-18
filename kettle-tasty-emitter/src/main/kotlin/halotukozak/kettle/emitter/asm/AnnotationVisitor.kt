package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.AnnotationVisitor as ASMAnnotationVisitor

open class AnnotationVisitor(val underlying: ASMAnnotationVisitor) {
    open fun visit(name: NonEmptyString?, value: Any?) = underlying.visit(name.toString(), value)

    open fun visitEnum(
        name: NonEmptyString?,
        descriptor: Descriptor?,
        value: String?,
    ) = underlying.visitEnum(name.toString(), descriptor.toString(), value)

    open fun visitAnnotation(name: NonEmptyString?, descriptor: Descriptor?): AnnotationVisitor? =
        underlying.visitAnnotation(name.toString(), descriptor.toString())?.toKettle()

    open fun visitArray(name: NonEmptyString): AnnotationVisitor? = underlying.visitArray(name.toString())?.toKettle()

    open fun visitEnd() = underlying.visitEnd()
}

fun ASMAnnotationVisitor.toKettle(): AnnotationVisitor = AnnotationVisitor(this)
