package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Handle
import org.objectweb.asm.ClassWriter as ASMClassWriter

internal open class ClassWriter private constructor(override val underlying: ASMClassWriter) :
    ClassVisitor(underlying) {
        internal constructor(
            flags: Int,
            reader: ClassReader? = null,
            commonSuperClass: ((JvmInternalName, JvmInternalName) -> JvmInternalName)? = null,
        ) : this(
            object : ASMClassWriter(reader?.underlying, flags) {
                override fun getCommonSuperClass(type1: String, type2: String): String = if (commonSuperClass != null) {
                    commonSuperClass(JvmInternalName(type1), JvmInternalName(type2)).toString()
                } else {
                    super.getCommonSuperClass(type1, type2)
                }
            },
        )

        internal open fun newClass(name: JvmInternalName): Int = underlying.newClass(name.toString())

        internal open fun newMethodType(methodDescriptor: Descriptor): Int =
            underlying.newMethodType(methodDescriptor.toString())

        internal open fun newModule(moduleName: NonEmptyString): Int = underlying.newModule(moduleName.toString())

        internal open fun newPackage(packageName: NonEmptyString): Int = underlying.newPackage(packageName.toString())

        internal open fun newHandle(
            tag: MethodHandleKind,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean = tag == MethodHandleKind.INVOKEINTERFACE,
        ): Int =
            underlying.newHandle(tag.underlying, owner.toString(), name.toString(), descriptor.toString(), isInterface)

        internal open fun newConstantDynamic(
            name: NonEmptyString,
            descriptor: Descriptor,
            bootstrapMethodHandle: Handle,
            vararg bootstrapMethodArguments: Any?,
        ): Int = underlying.newConstantDynamic(
            name.toString(),
            descriptor.toString(),
            bootstrapMethodHandle,
            *bootstrapMethodArguments,
        )

        internal open fun newInvokeDynamic(
            name: NonEmptyString,
            descriptor: Descriptor,
            bootstrapMethodHandle: Handle,
            vararg bootstrapMethodArguments: Any?,
        ): Int = underlying.newInvokeDynamic(
            name.toString(),
            descriptor.toString(),
            bootstrapMethodHandle,
            *bootstrapMethodArguments,
        )

        internal open fun newField(
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ): Int = underlying.newField(owner.toString(), name.toString(), descriptor.toString())

        internal open fun newMethod(
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ): Int = underlying.newMethod(owner.toString(), name.toString(), descriptor.toString(), isInterface)

        internal open fun newNameType(name: NonEmptyString, descriptor: Descriptor): Int =
            underlying.newNameType(name.toString(), descriptor.toString())

        internal fun toByteArray(): ByteArray = underlying.toByteArray()

        companion {
            internal const val COMPUTE_MAXS = ASMClassWriter.COMPUTE_MAXS
            internal const val COMPUTE_FRAMES = ASMClassWriter.COMPUTE_FRAMES
        }
    }
