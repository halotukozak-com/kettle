package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import org.objectweb.asm.Type as ASMType

@JvmInline
value class Type private constructor(val underlying: ASMType) {
    val elementType: Type
        get() = Type(underlying.elementType)

    val argumentTypes: List<Type>
        get() = underlying.argumentTypes.map { Type(it) }

    val returnType: Type
        get() = Type(underlying.returnType)

    val className: NonEmptyString
        get() = NES(underlying.className)

    val internalName: NonEmptyString
        get() = NES(underlying.internalName)

    val descriptor: NonEmptyString
        get() = NES(underlying.descriptor)

    val sort: Sort
        get() = Sort(underlying.sort)

    val dimensions: Int
        get() = underlying.dimensions

    val size: Int
        get() = underlying.size

    val argumentCount: Int
        get() = underlying.argumentCount

    val argumentsAndReturnSizes: Int
        get() = underlying.argumentsAndReturnSizes

    fun getOpcode(opcode: Opcode): Opcode = Opcode(underlying.getOpcode(opcode.underlying))

    override fun toString(): String = underlying.toString()

    companion object {
        val VOID: Type = Type(ASMType.VOID_TYPE)

        val BOOLEAN: Type = Type(ASMType.BOOLEAN_TYPE)

        val CHAR: Type = Type(ASMType.CHAR_TYPE)

        val BYTE: Type = Type(ASMType.BYTE_TYPE)

        val SHORT: Type = Type(ASMType.SHORT_TYPE)

        val INT: Type = Type(ASMType.INT_TYPE)

        val FLOAT: Type = Type(ASMType.FLOAT_TYPE)

        val LONG: Type = Type(ASMType.LONG_TYPE)

        val DOUBLE: Type = Type(ASMType.DOUBLE_TYPE)

        fun getType(typeDescriptor: NonEmptyString): Type = Type(ASMType.getType(typeDescriptor.toString()))

        /**
         * Returns the [Type] corresponding to the given class.
         *
         * @param clazz a class.
         * @return the [Type] corresponding to the given class.
         */
        fun getType(clazz: Class<*>): Type = Type(ASMType.getType(clazz))

        fun getType(constructor: Constructor<*>): Type = Type(ASMType.getType(constructor))

        fun getType(method: Method): Type = Type(ASMType.getType(method))

        fun getObjectType(internalName: NonEmptyString): Type = Type(ASMType.getObjectType(internalName.toString()))

        fun getObjectType(internalName: JvmInternalName): Type = getObjectType(internalName.toNonEmptyString())

        fun getMethodType(methodDescriptor: NonEmptyString): Type =
            Type(ASMType.getMethodType(methodDescriptor.toString()))

        fun getMethodType(returnType: Type, argumentTypes: List<Type>): Type = Type(
            ASMType.getMethodType(
                returnType.underlying,
                *argumentTypes.map { it.underlying }.toTypedArray(),
            ),
        )

        fun getArgumentTypes(methodDescriptor: NonEmptyString): List<Type> =
            ASMType.getArgumentTypes(methodDescriptor.toString()).map {
                Type(it)
            }

        fun getArgumentTypes(method: Method): List<Type> = ASMType.getArgumentTypes(method).map { Type(it) }

        fun getReturnType(methodDescriptor: NonEmptyString): Type =
            Type(ASMType.getReturnType(methodDescriptor.toString()))

        fun getReturnType(method: Method): Type = Type(ASMType.getReturnType(method))

        fun getInternalName(clazz: Class<*>): NonEmptyString = NES(ASMType.getInternalName(clazz))

        fun getDescriptor(clazz: Class<*>): NonEmptyString = NES(ASMType.getDescriptor(clazz))

        fun getConstructorDescriptor(constructor: Constructor<*>): NonEmptyString =
            NES(ASMType.getConstructorDescriptor(constructor))

        fun getMethodDescriptor(returnType: Type, argumentTypes: List<Type>): NonEmptyString = NES(
            ASMType.getMethodDescriptor(
                returnType.underlying,
                *argumentTypes.map { it.underlying }.toTypedArray(),
            ),
        )

        fun getMethodDescriptor(method: Method): String = ASMType.getMethodDescriptor(method)

        fun getArgumentCount(methodDescriptor: NonEmptyString): Int =
            ASMType.getArgumentCount(methodDescriptor.toString())

        fun getArgumentsAndReturnSizes(methodDescriptor: NonEmptyString): Int =
            ASMType.getArgumentsAndReturnSizes(methodDescriptor.toString())
    }

    @JvmInline
    value class Sort(val underlying: Int) {
        companion object {
            val VOID = Sort(ASMType.VOID)
            val BOOLEAN = Sort(ASMType.BOOLEAN)
            val CHAR = Sort(ASMType.CHAR)
            val BYTE = Sort(ASMType.BYTE)
            val SHORT = Sort(ASMType.SHORT)
            val INT = Sort(ASMType.INT)
            val FLOAT = Sort(ASMType.FLOAT)
            val LONG = Sort(ASMType.LONG)
            val DOUBLE = Sort(ASMType.DOUBLE)
            val ARRAY = Sort(ASMType.ARRAY)
            val OBJECT = Sort(ASMType.OBJECT)
            val METHOD = Sort(ASMType.METHOD)

            // 12 is ASMType.INTERNAL
            val INTERNAL = Sort(12)
        }
    }
}
