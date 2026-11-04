package dev.kettle.emitter

import dev.kettle.util.Name
import org.objectweb.asm.Handle
import org.objectweb.asm.ClassWriter as ASMClassWriter

open class ClassWriter private constructor(override val underlying: ASMClassWriter) : ClassVisitor(underlying) {
    constructor(flags: Int, reader: ClassReader? = null, commonSuperClass: ((Name, Name) -> Name)? = null) : this(
        object : ASMClassWriter(reader?.underlying, flags) {
            override fun getCommonSuperClass(type1: String, type2: String): String =
                if (commonSuperClass != null) commonSuperClass(Name(type1), Name(type2)).toString()
                else super.getCommonSuperClass(type1, type2)
        },
    )


    open fun newClass(name: Name): Int = underlying.newClass(name.toString())

    open fun newMethodType(methodDescriptor: Name): Int = underlying.newMethodType(methodDescriptor.toString())

    open fun newModule(moduleName: Name): Int = underlying.newModule(moduleName.toString())

    open fun newPackage(packageName: Name): Int = underlying.newPackage(packageName.toString())

    open fun newHandle(
        tag: MethodHandleKind,
        owner: Name,
        name: Name,
        descriptor: Name,
        isInterface: Boolean = tag == MethodHandleKind.INVOKEINTERFACE,
    ): Int = underlying.newHandle(tag.underlying, owner.toString(), name.toString(), descriptor.toString(), isInterface)

    open fun newConstantDynamic(
        name: Name,
        descriptor: Name,
        bootstrapMethodHandle: Handle,
        vararg bootstrapMethodArguments: Any?,
    ): Int = underlying.newConstantDynamic(
        name.toString(),
        descriptor.toString(),
        bootstrapMethodHandle,
        *bootstrapMethodArguments,
    )

    open fun newInvokeDynamic(
        name: Name,
        descriptor: Name,
        bootstrapMethodHandle: Handle,
        vararg bootstrapMethodArguments: Any?,
    ): Int = underlying.newInvokeDynamic(
        name.toString(),
        descriptor.toString(),
        bootstrapMethodHandle,
        *bootstrapMethodArguments,
    )

    open fun newField(
        owner: Name,
        name: Name,
        descriptor: Name,
    ): Int = underlying.newField(owner.toString(), name.toString(), descriptor.toString())

    open fun newMethod(
        owner: Name,
        name: Name,
        descriptor: Name,
        isInterface: Boolean,
    ): Int = underlying.newMethod(owner.toString(), name.toString(), descriptor.toString(), isInterface)

    open fun newNameType(name: Name, descriptor: Name): Int =
        underlying.newNameType(name.toString(), descriptor.toString())

    fun toByteArray(): ByteArray = underlying.toByteArray()

    companion {
        const val COMPUTE_MAXS = ASMClassWriter.COMPUTE_MAXS
        const val COMPUTE_FRAMES = ASMClassWriter.COMPUTE_FRAMES
    }
}
