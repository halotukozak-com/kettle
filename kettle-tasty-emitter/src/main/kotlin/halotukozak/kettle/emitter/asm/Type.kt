package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import org.objectweb.asm.Type as ASMType

@JvmInline
internal value class Type private constructor(internal val underlying: ASMType) {
    internal val elementType: Type
        get() = Type(underlying.elementType)

    internal val argumentTypes: List<Type>
        get() = underlying.argumentTypes.map { Type(it) }

    internal val returnType: Type
        get() = Type(underlying.returnType)

    internal val className: NonEmptyString
        get() = NES(underlying.className)

    internal val internalName: JvmInternalName
        get() = JvmInternalName(underlying.internalName)

    internal val descriptor: Descriptor
        get() = Descriptor(underlying.descriptor)

    internal val sort: Sort
        get() = Sort(underlying.sort)

    internal val dimensions: Int
        get() = underlying.dimensions

    internal val size: Int
        get() = underlying.size

    internal val argumentCount: Int
        get() = underlying.argumentCount

    internal val argumentsAndReturnSizes: Int
        get() = underlying.argumentsAndReturnSizes

    internal fun getOpcode(opcode: Opcode): Opcode = Opcode(underlying.getOpcode(opcode.underlying))

    override fun toString(): String = underlying.toString()

    internal companion object {
        internal val VOID: Type = Type(ASMType.VOID_TYPE)

        internal val BOOLEAN: Type = Type(ASMType.BOOLEAN_TYPE)

        internal val CHAR: Type = Type(ASMType.CHAR_TYPE)

        internal val BYTE: Type = Type(ASMType.BYTE_TYPE)

        internal val SHORT: Type = Type(ASMType.SHORT_TYPE)

        internal val INT: Type = Type(ASMType.INT_TYPE)

        internal val FLOAT: Type = Type(ASMType.FLOAT_TYPE)

        internal val LONG: Type = Type(ASMType.LONG_TYPE)

        internal val DOUBLE: Type = Type(ASMType.DOUBLE_TYPE)

        internal fun getType(typeDescriptor: Descriptor): Type = Type(ASMType.getType(typeDescriptor.toString()))

        /**
         * Returns the [Type] corresponding to the given class.
         *
         * @param clazz a class.
         * @return the [Type] corresponding to the given class.
         */
        internal fun getType(clazz: Class<*>): Type = Type(ASMType.getType(clazz))

        internal fun getType(constructor: Constructor<*>): Type = Type(ASMType.getType(constructor))

        internal fun getType(method: Method): Type = Type(ASMType.getType(method))

        internal fun getObjectType(internalName: JvmInternalName): Type =
            Type(ASMType.getObjectType(internalName.toString()))

        internal fun getMethodType(methodDescriptor: Descriptor): Type =
            Type(ASMType.getMethodType(methodDescriptor.toString()))

        internal fun getMethodType(returnType: Type, argumentTypes: List<Type>): Type = Type(
            ASMType.getMethodType(
                returnType.underlying,
                *argumentTypes.map { it.underlying }.toTypedArray(),
            ),
        )

        internal fun getArgumentTypes(methodDescriptor: Descriptor): List<Type> =
            ASMType.getArgumentTypes(methodDescriptor.toString()).map {
                Type(it)
            }

        internal fun getArgumentTypes(method: Method): List<Type> = ASMType.getArgumentTypes(method).map { Type(it) }

        internal fun getReturnType(methodDescriptor: Descriptor): Type =
            Type(ASMType.getReturnType(methodDescriptor.toString()))

        internal fun getReturnType(method: Method): Type = Type(ASMType.getReturnType(method))

        internal fun getInternalName(clazz: Class<*>): JvmInternalName = JvmInternalName(ASMType.getInternalName(clazz))

        internal fun getDescriptor(clazz: Class<*>): Descriptor = Descriptor(ASMType.getDescriptor(clazz))

        internal fun getConstructorDescriptor(constructor: Constructor<*>): Descriptor =
            Descriptor(ASMType.getConstructorDescriptor(constructor))

        internal fun getMethodDescriptor(returnType: Type, argumentTypes: List<Type>): Descriptor = Descriptor(
            ASMType.getMethodDescriptor(
                returnType.underlying,
                *argumentTypes.map { it.underlying }.toTypedArray(),
            ),
        )

        internal fun getMethodDescriptor(method: Method): Descriptor = Descriptor(ASMType.getMethodDescriptor(method))

        internal fun getArgumentCount(methodDescriptor: Descriptor): Int =
            ASMType.getArgumentCount(methodDescriptor.toString())

        internal fun getArgumentsAndReturnSizes(methodDescriptor: Descriptor): Int =
            ASMType.getArgumentsAndReturnSizes(methodDescriptor.toString())
    }

    @JvmInline
    internal value class Sort(internal val underlying: Int) {
        internal companion object {
            internal val VOID = Sort(ASMType.VOID)
            internal val BOOLEAN = Sort(ASMType.BOOLEAN)
            internal val CHAR = Sort(ASMType.CHAR)
            internal val BYTE = Sort(ASMType.BYTE)
            internal val SHORT = Sort(ASMType.SHORT)
            internal val INT = Sort(ASMType.INT)
            internal val FLOAT = Sort(ASMType.FLOAT)
            internal val LONG = Sort(ASMType.LONG)
            internal val DOUBLE = Sort(ASMType.DOUBLE)
            internal val ARRAY = Sort(ASMType.ARRAY)
            internal val OBJECT = Sort(ASMType.OBJECT)
            internal val METHOD = Sort(ASMType.METHOD)

            // 12 is ASMType.INTERNAL
            internal val INTERNAL = Sort(12)
        }
    }
}
