package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.AnnotationVisitor as ASMAnnotationVisitor

internal open class AnnotationVisitor(internal val underlying: ASMAnnotationVisitor) {
    internal open fun visit(name: NonEmptyString?, value: Any?) = underlying.visit(name.toString(), value)

    internal open fun visitEnum(
        name: NonEmptyString?,
        descriptor: Descriptor?,
        value: String?,
    ) = underlying.visitEnum(name.toString(), descriptor.toString(), value)

    internal open fun visitAnnotation(name: NonEmptyString?, descriptor: Descriptor?): AnnotationVisitor? =
        underlying.visitAnnotation(name.toString(), descriptor.toString())?.toKettle()

    internal open fun visitArray(name: NonEmptyString): AnnotationVisitor? =
        underlying.visitArray(name.toString())?.toKettle()

    internal open fun visitEnd() = underlying.visitEnd()
}

internal fun ASMAnnotationVisitor.toKettle(): AnnotationVisitor = AnnotationVisitor(this)
