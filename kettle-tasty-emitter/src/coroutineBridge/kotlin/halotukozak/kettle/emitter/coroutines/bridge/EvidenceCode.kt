package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnList
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.JumpInsnNode
import org.jetbrains.org.objectweb.asm.tree.LabelNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.TypeInsnNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/**
 * The instructions that stand in for each reified operation, for a host that holds the evidence of its type parameter
 * in the local [slot]. Each builder yields the code the hand-built rewriter emits for the same operation, so a variant
 * behaves the same whichever path made it; the value to test, cast or build from is already on the stack.
 *
 * The classes are derived from the evidence at each use rather than kept in locals of their own, which would move every
 * local of the host and which the transformer would have to spill: the raw class is `runtimeClass` of a `ClassTag` and
 * the Java class of the classifier of a `KType`, the boxed class the box of a primitive raw class.
 */
internal class EvidenceCode(private val evidence: ReifiedEvidence, private val slot: Int) {
    fun isCheck(nullable: Boolean): InsnList = code {
        val isNull = LabelNode()
        val end = LabelNode()
        if (nullable) {
            add(InsnNode(Opcodes.DUP))
            add(JumpInsnNode(Opcodes.IFNULL, isNull))
        }
        add(boxedClass())
        add(InsnNode(Opcodes.SWAP))
        invoke(Opcodes.INVOKEVIRTUAL, JvmTypes.CLASS, JvmNames.IS_INSTANCE, JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR)
        if (nullable) {
            add(JumpInsnNode(Opcodes.GOTO, end))
            add(isNull)
            add(InsnNode(Opcodes.POP))
            add(InsnNode(Opcodes.ICONST_1))
            add(end)
        }
    }

    /** `null is T`: whether the type of the `KType` evidence admits null. */
    fun admitsNull(): InsnList = code {
        add(load())
        invoke(
            Opcodes.INVOKEINTERFACE,
            JvmTypes.KTYPE,
            JvmNames.IS_MARKED_NULLABLE,
            JvmNames.NO_ARG_BOOLEAN_DESCRIPTOR,
            isInterface = true,
        )
    }

    fun cast(bound: String): InsnList = code {
        add(boxedClass())
        add(InsnNode(Opcodes.SWAP))
        invoke(Opcodes.INVOKEVIRTUAL, JvmTypes.CLASS, JvmNames.CAST, OBJECT_TO_OBJECT)
        checkcastUnlessObject(bound)
    }

    fun safeCast(bound: String): InsnList = code {
        val matched = LabelNode()
        add(InsnNode(Opcodes.DUP))
        add(boxedClass())
        add(InsnNode(Opcodes.SWAP))
        invoke(Opcodes.INVOKEVIRTUAL, JvmTypes.CLASS, JvmNames.IS_INSTANCE, JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR)
        add(JumpInsnNode(Opcodes.IFNE, matched))
        add(InsnNode(Opcodes.POP))
        add(InsnNode(Opcodes.ACONST_NULL))
        add(matched)
        checkcastUnlessObject(bound)
    }

    /**
     * `T::class.java`, which is the box of a primitive as kotlinc inlines it, and for a class literal of `Array<T>`
     * nested [rank] times the class of an empty array of the box.
     */
    fun classLiteral(rank: Int): InsnList = code {
        add(boxedClass())
        if (rank == 0) return@code
        repeat(rank) {
            add(InsnNode(Opcodes.ICONST_0))
            invoke(Opcodes.INVOKESTATIC, JvmTypes.REFLECT_ARRAY, JvmNames.NEW_INSTANCE, CLASS_AND_INT_TO_OBJECT)
            invoke(Opcodes.INVOKEVIRTUAL, JvmTypes.OBJECT, JvmNames.GET_CLASS, JvmNames.NO_ARG_CLASS_DESCRIPTOR)
        }
    }

    /** `arrayOfNulls<T>(n)`: the length on the stack becomes an array of the box, cast to an array of [elements]. */
    fun newArray(elements: String): InsnList = code {
        add(boxedClass())
        add(InsnNode(Opcodes.SWAP))
        invoke(Opcodes.INVOKESTATIC, JvmTypes.REFLECT_ARRAY, JvmNames.NEW_INSTANCE, CLASS_AND_INT_TO_OBJECT)
        add(TypeInsnNode(Opcodes.CHECKCAST, arrayTypeOf(elements)))
    }

    /** `enumValues<T>()`: the constants of the boxed enum class, as an array of [elements]. */
    fun enumConstants(elements: String): InsnList = code {
        add(boxedClass())
        invoke(
            Opcodes.INVOKEVIRTUAL,
            JvmTypes.CLASS,
            JvmNames.GET_ENUM_CONSTANTS,
            JvmNames.NO_ARG_OBJECT_ARRAY_DESCRIPTOR,
        )
        add(TypeInsnNode(Opcodes.CHECKCAST, arrayTypeOf(elements)))
    }

    /** The class `enumValueOf<T>(name)` looks the constant up in. */
    fun enumClass(): InsnList = boxedClass()

    /**
     * `typeOf<T>()` over a `ClassTag`, which holds no type arguments: the type of the raw class, marked nullable for
     * `typeOf<T?>()`. A parameter that is read as a type argument is given a `KType` instead.
     */
    fun typeOfClass(nullable: Boolean): InsnList = code {
        add(rawClass())
        invoke(
            Opcodes.INVOKESTATIC,
            JvmTypes.REFLECTION,
            if (nullable) JvmNames.NULLABLE_TYPE_OF else JvmNames.TYPE_OF,
            Descriptor("(${JvmTypes.CLASS_DESCRIPTOR})${JvmTypes.KTYPE_DESCRIPTOR}"),
        )
    }

    /** The evidence itself, the `KType` an extra parameter of a cloned class takes. */
    fun evidenceValue(): InsnList = code { add(load()) }

    /** The raw class of the evidence, an extra parameter of a cloned class. */
    fun rawClassValue(): InsnList = rawClass()

    /** The boxed class of the evidence, an extra parameter of a cloned class. */
    fun boxedClassValue(): InsnList = boxedClass()

    /** `typeOf<T>()`, or with [nullable] `typeOf<T?>()`, built as `nullableTypeOf` from the class and arguments of the evidence. */
    fun typeOf(nullable: Boolean): InsnList = code {
        add(load())
        if (!nullable) return@code
        classOfKType()
        add(load())
        invoke(
            Opcodes.INVOKEINTERFACE,
            JvmTypes.KTYPE,
            JvmNames.GET_ARGUMENTS,
            Descriptor("()${JvmTypes.JAVA_UTIL_LIST.asDescriptor()}"),
            isInterface = true,
        )
        add(InsnNode(Opcodes.ICONST_0))
        add(TypeInsnNode(Opcodes.ANEWARRAY, JvmTypes.KTYPE_PROJECTION.toString()))
        invoke(
            Opcodes.INVOKEINTERFACE,
            JvmTypes.JAVA_UTIL_LIST,
            JvmNames.TO_ARRAY,
            OBJECT_ARRAY_TO_OBJECT_ARRAY,
            isInterface = true,
        )
        add(TypeInsnNode(Opcodes.CHECKCAST, "[${JvmTypes.KTYPE_PROJECTION.asDescriptor()}"))
        invoke(
            Opcodes.INVOKESTATIC,
            JvmTypes.REFLECTION,
            JvmNames.NULLABLE_TYPE_OF,
            Descriptor(
                "(${JvmTypes.CLASS_DESCRIPTOR}[${JvmTypes.KTYPE_PROJECTION.asDescriptor()})${JvmTypes.KTYPE_DESCRIPTOR}",
            ),
        )
    }

    private fun load(): VarInsnNode = VarInsnNode(Opcodes.ALOAD, slot)

    private fun rawClass(): InsnList = code {
        if (!evidence.isKType && !evidence.isClassTag) {
            refuse(
                "the evidence ${evidence.name} is the object of a generic superclass, which holds no class to test or read",
            )
        }
        add(load())
        if (evidence.isKType) {
            classOfKType()
        } else {
            invoke(
                Opcodes.INVOKEINTERFACE,
                JvmTypes.SCALA_CLASS_TAG,
                JvmNames.RUNTIME_CLASS,
                JvmNames.NO_ARG_CLASS_DESCRIPTOR,
                isInterface = true,
            )
        }
    }

    /** The raw class widened to the box of a primitive class, which is what `isInstance` and `cast` can test against. */
    private fun boxedClass(): InsnList = code {
        add(rawClass())
        invoke(
            Opcodes.INVOKESTATIC,
            JvmTypes.METHOD_TYPE,
            JvmNames.METHOD_TYPE_FACTORY,
            JvmNames.CLASS_TO_METHOD_TYPE_DESCRIPTOR,
        )
        invoke(Opcodes.INVOKEVIRTUAL, JvmTypes.METHOD_TYPE, JvmNames.WRAP, JvmNames.NO_ARG_METHOD_TYPE_DESCRIPTOR)
        invoke(Opcodes.INVOKEVIRTUAL, JvmTypes.METHOD_TYPE, JvmNames.RETURN_TYPE, JvmNames.NO_ARG_CLASS_DESCRIPTOR)
    }

    private class Code {
        val list = InsnList()

        fun add(node: AbstractInsnNode) = list.add(node)

        fun add(nodes: InsnList) = list.add(nodes)

        fun invoke(
            opcode: Int,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean = false,
        ) {
            list.add(MethodInsnNode(opcode, owner.toString(), name.toString(), descriptor.toString(), isInterface))
        }

        /** The `Class` of the classifier of the `KType` on the stack, as `T::class.java` is for a class literal. */
        fun classOfKType() {
            invoke(
                Opcodes.INVOKEINTERFACE,
                JvmTypes.KTYPE,
                JvmNames.GET_CLASSIFIER,
                Descriptor("()${JvmTypes.KCLASSIFIER.asDescriptor()}"),
                isInterface = true,
            )
            list.add(TypeInsnNode(Opcodes.CHECKCAST, JvmTypes.KCLASS.toString()))
            invoke(
                Opcodes.INVOKESTATIC,
                JvmTypes.JVM_CLASS_MAPPING,
                JvmNames.GET_JAVA_CLASS,
                Descriptor("(${JvmTypes.KCLASS.asDescriptor()})${JvmTypes.CLASS_DESCRIPTOR}"),
            )
        }

        fun checkcastUnlessObject(bound: String) {
            if (bound != JvmTypes.OBJECT.toString()) list.add(TypeInsnNode(Opcodes.CHECKCAST, bound))
        }
    }

    private fun code(build: Code.() -> Unit): InsnList = Code().apply(build).list

    private companion object {
        val OBJECT_TO_OBJECT = Descriptor("(${JvmTypes.OBJECT_DESCRIPTOR})${JvmTypes.OBJECT_DESCRIPTOR}")
        val CLASS_AND_INT_TO_OBJECT = Descriptor("(${JvmTypes.CLASS_DESCRIPTOR}I)${JvmTypes.OBJECT_DESCRIPTOR}")
        val OBJECT_ARRAY_TO_OBJECT_ARRAY =
            Descriptor("([${JvmTypes.OBJECT_DESCRIPTOR})[${JvmTypes.OBJECT_DESCRIPTOR}")

        fun arrayTypeOf(elements: String): String =
            if (elements.startsWith("[")) "[$elements" else "[${JvmInternalName(elements).asDescriptor()}"
    }
}
