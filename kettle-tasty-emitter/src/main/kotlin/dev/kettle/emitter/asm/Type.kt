package dev.kettle.emitter

import dev.kettle.util.Name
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

    val className: Name
        get() = Name(underlying.className)

    val internalName: Name
        get() = Name(underlying.internalName)

    val descriptor: Name
        get() = Name(underlying.descriptor)

    val sort: Sort
        get() = Sort.entries[underlying.sort]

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

    enum class Sort {
        VOID,
        BOOLEAN,
        CHAR,
        BYTE,
        SHORT,
        INT,
        FLOAT,
        LONG,
        DOUBLE,
        ARRAY,
        OBJECT,
        METHOD,
        INTERNAL
    }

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

        fun getType(typeDescriptor: Name): Type = Type(ASMType.getType(typeDescriptor.toString()))

        /**
         * Returns the [Type] corresponding to the given class.
         *
         * @param clazz a class.
         * @return the [Type] corresponding to the given class.
         */
        fun getType(clazz: Class<*>): Type = Type(ASMType.getType(clazz))

        fun getType(constructor: Constructor<*>): Type = Type(ASMType.getType(constructor))

        fun getType(method: Method): Type = Type(ASMType.getType(method))

        fun getObjectType(internalName: Name): Type = Type(ASMType.getObjectType(internalName.toString()))

        fun getMethodType(methodDescriptor: Name): Type = Type(ASMType.getMethodType(methodDescriptor.toString()))

        fun getMethodType(returnType: Type, argumentTypes: List<Type>): Type = Type(
            ASMType.getMethodType(
                returnType.underlying,
                *argumentTypes.map { it.underlying }.toTypedArray(),
            ),
        )

        fun getArgumentTypes(methodDescriptor: Name): List<Type> =
            ASMType.getArgumentTypes(methodDescriptor.toString()).map { Type(it) }

        fun getArgumentTypes(method: Method): List<Type> = ASMType.getArgumentTypes(method).map { Type(it) }

        fun getReturnType(methodDescriptor: Name): Type = Type(ASMType.getReturnType(methodDescriptor.toString()))

        fun getReturnType(method: Method): Type = Type(ASMType.getReturnType(method))

        fun getInternalName(clazz: Class<*>): Name = Name(ASMType.getInternalName(clazz))

        fun getDescriptor(clazz: Class<*>): Name = Name(ASMType.getDescriptor(clazz))

        fun getConstructorDescriptor(constructor: Constructor<*>): Name =
            Name(ASMType.getConstructorDescriptor(constructor))

        fun getMethodDescriptor(returnType: Type, argumentTypes: List<Type>): Name = Name(
            ASMType.getMethodDescriptor(
                returnType.underlying,
                *argumentTypes.map { it.underlying }.toTypedArray(),
            ),
        )

        fun getMethodDescriptor(method: Method): String = ASMType.getMethodDescriptor(method)

        fun getArgumentCount(methodDescriptor: Name): Int = ASMType.getArgumentCount(methodDescriptor.toString())

        fun getArgumentsAndReturnSizes(methodDescriptor: Name): Int =
            ASMType.getArgumentsAndReturnSizes(methodDescriptor.toString())
    }
}
