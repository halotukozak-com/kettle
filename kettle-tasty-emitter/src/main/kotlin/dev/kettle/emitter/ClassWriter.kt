package dev.kettle.emitter

import dev.kettle.util.Name
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Handle
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.ModuleVisitor
import org.objectweb.asm.RecordComponentVisitor
import org.objectweb.asm.TypePath

/**
 * A thin, open subclass of [org.objectweb.asm.ClassWriter] -- every original `String`/`Array`-based
 * method stays inherited unchanged (so a subclass can still override `getCommonSuperClass`/`getClassLoader`
 * and the real ASM frame computation keeps calling it virtually), plus a parallel set of overloads using
 * [Name] and [List] instead of raw `String`/`Array`, with Kettle's own sensible defaults.
 */
open class ClassWriter : org.objectweb.asm.ClassWriter {
    constructor(flags: Int) : super(flags)
    constructor(classReader: ClassReader, flags: Int) : super(classReader, flags)

    fun visit(
        version: Int,
        access: Int,
        name: Name,
        signature: String? = null,
        superName: Name? = null,
        interfaces: List<Name> = emptyList(),
    ) {
        super.visit(
            version,
            access,
            name.toString(),
            signature,
            superName?.toString(),
            interfaces.takeIf { it.isNotEmpty() }?.map { it.toString() }?.toTypedArray(),
        )
    }

    fun visitModule(
        name: Name,
        access: Int,
        version: String? = null,
    ): ModuleVisitor = super.visitModule(name.toString(), access, version)

    fun visitNestHost(nestHost: Name) {
        super.visitNestHost(nestHost.toString())
    }

    fun visitOuterClass(
        owner: Name,
        name: Name? = null,
        descriptor: Name? = null,
    ) {
        super.visitOuterClass(owner.toString(), name?.toString(), descriptor?.toString())
    }

    fun visitAnnotation(descriptor: Name, visible: Boolean): AnnotationVisitor =
        super.visitAnnotation(descriptor.toString(), visible)

    fun visitTypeAnnotation(
        typeRef: Int,
        typePath: TypePath?,
        descriptor: Name,
        visible: Boolean,
    ): AnnotationVisitor = super.visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)

    fun visitNestMember(nestMember: Name) {
        super.visitNestMember(nestMember.toString())
    }

    fun visitPermittedSubclass(permittedSubclass: Name) {
        super.visitPermittedSubclass(permittedSubclass.toString())
    }

    fun visitInnerClass(
        name: Name,
        outerName: Name? = null,
        innerName: Name? = null,
        access: Int,
    ) {
        super.visitInnerClass(name.toString(), outerName?.toString(), innerName?.toString(), access)
    }

    fun visitRecordComponent(
        name: Name,
        descriptor: Name,
        signature: String? = null,
    ): RecordComponentVisitor = super.visitRecordComponent(name.toString(), descriptor.toString(), signature)

    fun visitField(
        access: Int,
        name: Name,
        descriptor: Name,
        signature: String? = null,
        value: Any? = null,
    ): FieldVisitor = super.visitField(access, name.toString(), descriptor.toString(), signature, value)

    fun visitMethod(
        access: Int,
        name: Name,
        descriptor: Name,
        signature: String? = null,
        exceptions: List<Name> = emptyList(),
    ): MethodVisitor = super.visitMethod(
        access,
        name.toString(),
        descriptor.toString(),
        signature,
        exceptions.takeIf { it.isNotEmpty() }?.map { it.toString() }?.toTypedArray(),
    )

    // -----------------------------------------------------------------------------------------------
    // Constant-pool helpers (Name-based overloads of ClassWriter's own `new*` methods)
    // -----------------------------------------------------------------------------------------------

    fun newClass(name: Name): Int = super.newClass(name.toString())

    fun newMethodType(methodDescriptor: Name): Int = super.newMethodType(methodDescriptor.toString())

    fun newModule(moduleName: Name): Int = super.newModule(moduleName.toString())

    fun newPackage(packageName: Name): Int = super.newPackage(packageName.toString())

    fun newHandle(
        tag: Int,
        owner: Name,
        name: Name,
        descriptor: Name,
        isInterface: Boolean = tag == org.objectweb.asm.Opcodes.H_INVOKEINTERFACE,
    ): Int = super.newHandle(tag, owner.toString(), name.toString(), descriptor.toString(), isInterface)

    fun newConstantDynamic(
        name: Name,
        descriptor: Name,
        bootstrapMethodHandle: Handle,
        vararg bootstrapMethodArguments: Any?,
    ): Int = super.newConstantDynamic(
        name.toString(),
        descriptor.toString(),
        bootstrapMethodHandle,
        *bootstrapMethodArguments,
    )

    fun newInvokeDynamic(
        name: Name,
        descriptor: Name,
        bootstrapMethodHandle: Handle,
        vararg bootstrapMethodArguments: Any?,
    ): Int = super.newInvokeDynamic(
        name.toString(),
        descriptor.toString(),
        bootstrapMethodHandle,
        *bootstrapMethodArguments,
    )

    fun newField(
        owner: Name,
        name: Name,
        descriptor: Name,
    ): Int = super.newField(owner.toString(), name.toString(), descriptor.toString())

    fun newMethod(
        owner: Name,
        name: Name,
        descriptor: Name,
        isInterface: Boolean,
    ): Int = super.newMethod(owner.toString(), name.toString(), descriptor.toString(), isInterface)

    fun newNameType(name: Name, descriptor: Name): Int = super.newNameType(name.toString(), descriptor.toString())

    companion object {
        const val COMPUTE_MAXS: Int = org.objectweb.asm.ClassWriter.COMPUTE_MAXS
        const val COMPUTE_FRAMES: Int = org.objectweb.asm.ClassWriter.COMPUTE_FRAMES
    }
}
