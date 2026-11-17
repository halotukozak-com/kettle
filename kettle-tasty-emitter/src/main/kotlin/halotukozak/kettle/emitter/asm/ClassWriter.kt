package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Handle
import org.objectweb.asm.ClassReader as ASMClassReader
import org.objectweb.asm.ClassWriter as ASMClassWriter

open class ClassWriter private constructor(override val underlying: ASMClassWriter) : ClassVisitor(underlying) {
    constructor(
        flags: Int,
        reader: ClassReader? = null,
        commonSuperClass: ((NonEmptyString, NonEmptyString) -> NonEmptyString)? = null,
    ) : this(
        CommonSuperClassWriter(reader?.underlying, flags, commonSuperClass),
    )


    open fun newClass(name: NonEmptyString): Int = underlying.newClass(name.toString())

    open fun newMethodType(methodDescriptor: NonEmptyString): Int =
        underlying.newMethodType(methodDescriptor.toString())

    open fun newModule(moduleName: NonEmptyString): Int = underlying.newModule(moduleName.toString())

    open fun newPackage(packageName: NonEmptyString): Int = underlying.newPackage(packageName.toString())

    open fun newHandle(
        tag: MethodHandleKind,
        owner: NonEmptyString,
        name: NonEmptyString,
        descriptor: NonEmptyString,
        isInterface: Boolean = tag == MethodHandleKind.INVOKEINTERFACE,
    ): Int = underlying.newHandle(tag.underlying, owner.toString(), name.toString(), descriptor.toString(), isInterface)

    open fun newConstantDynamic(
        name: NonEmptyString,
        descriptor: NonEmptyString,
        bootstrapMethodHandle: Handle,
        vararg bootstrapMethodArguments: Any?,
    ): Int = underlying.newConstantDynamic(
        name.toString(),
        descriptor.toString(),
        bootstrapMethodHandle,
        *bootstrapMethodArguments,
    )

    open fun newInvokeDynamic(
        name: NonEmptyString,
        descriptor: NonEmptyString,
        bootstrapMethodHandle: Handle,
        vararg bootstrapMethodArguments: Any?,
    ): Int = underlying.newInvokeDynamic(
        name.toString(),
        descriptor.toString(),
        bootstrapMethodHandle,
        *bootstrapMethodArguments,
    )

    open fun newField(
        owner: NonEmptyString,
        name: NonEmptyString,
        descriptor: NonEmptyString,
    ): Int = underlying.newField(owner.toString(), name.toString(), descriptor.toString())

    open fun newMethod(
        owner: NonEmptyString,
        name: NonEmptyString,
        descriptor: NonEmptyString,
        isInterface: Boolean,
    ): Int = underlying.newMethod(owner.toString(), name.toString(), descriptor.toString(), isInterface)

    open fun newNameType(name: NonEmptyString, descriptor: NonEmptyString): Int =
        underlying.newNameType(name.toString(), descriptor.toString())

    fun toByteArray(): ByteArray = underlying.toByteArray()

    companion {
        const val COMPUTE_MAXS = ASMClassWriter.COMPUTE_MAXS
        const val COMPUTE_FRAMES = ASMClassWriter.COMPUTE_FRAMES
    }
}

private class CommonSuperClassWriter(
    reader: ASMClassReader?,
    flags: Int,
    private val commonSuperClass: ((NonEmptyString, NonEmptyString) -> NonEmptyString)?,
) : ASMClassWriter(reader, flags) {
    override fun getCommonSuperClass(type1: String, type2: String): String =
        if (commonSuperClass != null) commonSuperClass(NES(type1), NES(type2)).toString()
        else super.getCommonSuperClass(type1, type2)
}
