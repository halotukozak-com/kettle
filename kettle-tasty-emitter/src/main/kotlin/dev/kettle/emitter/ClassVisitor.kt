package dev.kettle.emitter

import dev.kettle.util.Name
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.ModuleVisitor
import org.objectweb.asm.RecordComponentVisitor
import org.objectweb.asm.TypePath

/**
 * Name/List-based overloads of [ClassVisitor]'s own String/Array-based visit methods, with Kettle's
 * own sensible defaults. Declared as extensions on [ClassVisitor] itself -- not on
 * [org.objectweb.asm.ClassWriter] -- so they apply polymorphically to any visitor in a chain,
 * [org.objectweb.asm.ClassWriter] included, since it is one.
 */
fun ClassVisitor.visit(
    version: Int,
    access: Int,
    name: Name,
    signature: String? = null,
    superName: Name? = null,
    interfaces: List<Name> = emptyList(),
) {
    visit(
        version,
        access,
        name.toString(),
        signature,
        superName?.toString(),
        interfaces.takeIf { it.isNotEmpty() }?.map { it.toString() }?.toTypedArray(),
    )
}

fun ClassVisitor.visitModule(name: Name, access: Int, version: String? = null): ModuleVisitor =
    visitModule(name.toString(), access, version)

fun ClassVisitor.visitNestHost(nestHost: Name) {
    visitNestHost(nestHost.toString())
}

fun ClassVisitor.visitOuterClass(owner: Name, name: Name? = null, descriptor: Name? = null) {
    visitOuterClass(owner.toString(), name?.toString(), descriptor?.toString())
}

fun ClassVisitor.visitAnnotation(descriptor: Name, visible: Boolean): AnnotationVisitor =
    visitAnnotation(descriptor.toString(), visible)

fun ClassVisitor.visitTypeAnnotation(
    typeRef: Int,
    typePath: TypePath?,
    descriptor: Name,
    visible: Boolean,
): AnnotationVisitor = visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)

fun ClassVisitor.visitNestMember(nestMember: Name) {
    visitNestMember(nestMember.toString())
}

fun ClassVisitor.visitPermittedSubclass(permittedSubclass: Name) {
    visitPermittedSubclass(permittedSubclass.toString())
}

fun ClassVisitor.visitInnerClass(
    name: Name,
    outerName: Name? = null,
    innerName: Name? = null,
    access: Int,
) {
    visitInnerClass(name.toString(), outerName?.toString(), innerName?.toString(), access)
}

fun ClassVisitor.visitRecordComponent(
    name: Name,
    descriptor: Name,
    signature: String? = null,
): RecordComponentVisitor = visitRecordComponent(name.toString(), descriptor.toString(), signature)

fun ClassVisitor.visitField(
    access: Int,
    name: Name,
    descriptor: Name,
    signature: String? = null,
    value: Any? = null,
): FieldVisitor = visitField(access, name.toString(), descriptor.toString(), signature, value)

fun ClassVisitor.visitMethod(
    access: Int,
    name: Name,
    descriptor: Name,
    signature: String? = null,
    exceptions: List<Name> = emptyList(),
): MethodVisitor = visitMethod(
    access,
    name.toString(),
    descriptor.toString(),
    signature,
    exceptions.takeIf { it.isNotEmpty() }?.map { it.toString() }?.toTypedArray(),
)
