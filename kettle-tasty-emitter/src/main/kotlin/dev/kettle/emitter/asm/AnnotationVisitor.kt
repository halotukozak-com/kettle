package dev.kettle.emitter

import dev.kettle.util.Name
import org.objectweb.asm.AnnotationVisitor as ASMAnnotationVisitor

open class AnnotationVisitor(val underlying: ASMAnnotationVisitor) {
    open fun visit(name: Name?, value: Any?) = underlying.visit(name.toString(), value)

    open fun visitEnum(
        name: Name?,
        descriptor: Name?,
        value: String?,
    ) = underlying.visitEnum(name.toString(), descriptor.toString(), value)

    open fun visitAnnotation(name: Name?, descriptor: Name?): AnnotationVisitor? =
        underlying.visitAnnotation(name.toString(), descriptor.toString())?.toKettle()

    open fun visitArray(name: Name): AnnotationVisitor? = underlying.visitArray(name.toString())?.toKettle()

    open fun visitEnd() = underlying.visitEnd()
}

fun ASMAnnotationVisitor.toKettle(): AnnotationVisitor = AnnotationVisitor(this)
