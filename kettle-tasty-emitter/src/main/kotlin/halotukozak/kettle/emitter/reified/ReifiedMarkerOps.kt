package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Label

/**
 * The instructions that stand in for a reified operation once its type is a `Class` held by the caller:
 * [loadBoxed] pushes the boxed class of the type parameter, the value to test or cast is already on the stack.
 */
internal object ReifiedMarkerOps {
    const val NEW_ARRAY_KIND = 0
    const val AS_KIND = 1
    const val SAFE_AS_KIND = 2
    const val IS_KIND = 3
    const val CLASS_LITERAL_KIND = 4
    const val ENUM_KIND = 5
    const val TYPE_OF_KIND = 6

    val CLASS_VARIANT_KINDS =
        setOf(NEW_ARRAY_KIND, AS_KIND, SAFE_AS_KIND, IS_KIND, CLASS_LITERAL_KIND, ENUM_KIND, TYPE_OF_KIND)

    private val NULLABLE_NAME_KINDS =
        setOf(NEW_ARRAY_KIND, AS_KIND, SAFE_AS_KIND, IS_KIND, CLASS_LITERAL_KIND, TYPE_OF_KIND)

    private val KCLASS = JvmInternalName("kotlin/reflect/KClass")
    private val KTYPE_PROJECTION = JvmInternalName("kotlin/reflect/KTypeProjection")
    private val REFLECTION = JvmInternalName("kotlin/jvm/internal/Reflection")
    private val JVM_CLASS_MAPPING = JvmInternalName("kotlin/jvm/JvmClassMappingKt")

    private val REFLECT_ARRAY = JvmInternalName("java/lang/reflect/Array")

    private val CASTING_CONTINUATION = JvmInternalName("halotukozak/kettle/runtime/CastingContinuation")
    private val REPLACING_CONTINUATION = JvmInternalName("halotukozak/kettle/runtime/ReplacingContinuation")
    private val HOLD_RESULT = NES("hold")
    private val REPLACED_RESULT = NES("result")
    private val CAST_RESULT = NES("cast")
    private val WRAP_CONTINUATION = NES("wrap")
    private val NEW_INSTANCE = NES("newInstance")
    private val GET_CLASS = NES("getClass")
    private val CLASS_AND_INT_TO_OBJECT =
        Descriptor("(${JvmTypes.CLASS_DESCRIPTOR}I)${JvmTypes.OBJECT_DESCRIPTOR}")
    private val CONTINUATION_AND_OBJECT_TO_CONTINUATION = Descriptor(
        "(${JvmTypes.CONTINUATION_DESCRIPTOR}${JvmTypes.OBJECT_DESCRIPTOR})${JvmTypes.CONTINUATION_DESCRIPTOR}",
    )
    private val TWO_OBJECTS_TO_OBJECT = Descriptor(
        "(${JvmTypes.OBJECT_DESCRIPTOR}${JvmTypes.OBJECT_DESCRIPTOR})${JvmTypes.OBJECT_DESCRIPTOR}",
    )
    private val OBJECT_AND_CLASS_TO_OBJECT =
        Descriptor("(${JvmTypes.OBJECT_DESCRIPTOR}${JvmTypes.CLASS_DESCRIPTOR})${JvmTypes.OBJECT_DESCRIPTOR}")
    private val CONTINUATION_TO_CONTINUATION = Descriptor(
        "(${JvmTypes.CONTINUATION_DESCRIPTOR})${JvmTypes.CONTINUATION_DESCRIPTOR}",
    )
    private val CONTINUATION_AND_CLASS_TO_CONTINUATION = Descriptor(
        "(${JvmTypes.CONTINUATION_DESCRIPTOR}${JvmTypes.CLASS_DESCRIPTOR})${JvmTypes.CONTINUATION_DESCRIPTOR}",
    )

    val MARKER = NES("reifiedOperationMarker")
    val NEED_CLASS_REIFICATION = NES("needClassReification")

    /**
     * `x is T`, or with [nullable] `x is T?`: null is an instance, the shape kotlinc inlines
     * (`dup; ifnull Lnull; <test>; goto Lend; Lnull: pop; iconst_1; Lend:`). One int replaces the value either way.
     */
    fun MethodVisitor.isCheck(nullable: Boolean, loadBoxed: MethodVisitor.() -> Unit) {
        val isNull = Label()
        val end = Label()
        if (nullable) {
            visitInsn(Opcode.DUP)
            visitJumpInsn(Opcode.IFNULL, isNull)
        }
        loadBoxed()
        visitInsn(Opcode.SWAP)
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmTypes.CLASS,
            NES("isInstance"),
            JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR,
            false,
        )
        if (!nullable) return
        visitJumpInsn(Opcode.GOTO, end)
        visitLabel(isNull)
        visitInsn(Opcode.POP)
        visitInsn(Opcode.ICONST_1)
        visitLabel(end)
    }

    /** `Class.cast`, then a `checkcast` to [bound] (a bounded type parameter) so later bytecode keeps its static type. */
    fun MethodVisitor.cast(bound: JvmInternalName, loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        visitInsn(Opcode.SWAP)
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmTypes.CLASS,
            NES("cast"),
            Descriptor("(Ljava/lang/Object;)Ljava/lang/Object;"),
            false,
        )
        if (bound != JvmTypes.OBJECT) visitTypeInsn(Opcode.CHECKCAST, bound)
    }

    /**
     * `callee(...) as T` on the result of a suspend call: `COROUTINE_SUSPENDED` goes up unchanged and any other value
     * is cast to the boxed class that [loadBoxed] pushes. The cast of the value a suspension resumes with is made by
     * the continuation [wrapContinuation] builds.
     */
    fun MethodVisitor.castSuspendResult(loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        visitMethodInsn(Opcode.INVOKESTATIC, CASTING_CONTINUATION, CAST_RESULT, OBJECT_AND_CLASS_TO_OBJECT, false)
    }

    /** Replaces the `Continuation` on the stack by one that casts the value it is resumed with to the boxed class. */
    fun MethodVisitor.wrapContinuation(loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            CASTING_CONTINUATION,
            WRAP_CONTINUATION,
            CONTINUATION_AND_CLASS_TO_CONTINUATION,
            false,
        )
    }

    /**
     * Replaces the `Continuation` on the stack by one that resumes the host's caller with the value of the local the
     * host returns after dropping the callee's result, see [holdResult].
     */
    fun MethodVisitor.wrapReplacing() {
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            REPLACING_CONTINUATION,
            WRAP_CONTINUATION,
            CONTINUATION_TO_CONTINUATION,
            false,
        )
    }

    /** Tells the `Continuation` on the stack the value to resume with, before the suspending call that takes it. */
    fun MethodVisitor.holdResult(loadValue: MethodVisitor.() -> Unit) {
        loadValue()
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            REPLACING_CONTINUATION,
            HOLD_RESULT,
            CONTINUATION_AND_OBJECT_TO_CONTINUATION,
            false,
        )
    }

    /** The return after the call: the callee's result on the stack gives way to the value, unless it suspended. */
    fun MethodVisitor.returnReplaced() {
        visitMethodInsn(Opcode.INVOKESTATIC, REPLACING_CONTINUATION, REPLACED_RESULT, TWO_OBJECTS_TO_OBJECT, false)
    }

    /**
     * `arrayOfNulls<T>(n)` and the other array creations of a reified element type: turns the length on the stack into
     * an array of the boxed class, then `checkcast`s to an array of [elements] (the placeholder's element type).
     */
    fun MethodVisitor.newArray(elements: JvmInternalName, loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        visitInsn(Opcode.SWAP)
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            REFLECT_ARRAY,
            NEW_INSTANCE,
            CLASS_AND_INT_TO_OBJECT,
            false,
        )
        visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("[L$elements;"))
    }

    /**
     * `Array<T>::class`, or the same nested [rank] times: the class of an empty array of the boxed class, which is the
     * class of every array of it.
     */
    fun MethodVisitor.arrayClass(rank: Int, loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        repeat(rank) {
            visitInsn(Opcode.ICONST_0)
            visitMethodInsn(Opcode.INVOKESTATIC, REFLECT_ARRAY, NEW_INSTANCE, CLASS_AND_INT_TO_OBJECT, false)
            visitMethodInsn(Opcode.INVOKEVIRTUAL, JvmTypes.OBJECT, GET_CLASS, JvmNames.NO_ARG_CLASS_DESCRIPTOR, false)
        }
    }

    /** The number of array dimensions a class-literal marker names (`[T` is one), zero for the other markers. */
    fun arrayRank(name: String, kind: Int): Int =
        if (kind == CLASS_LITERAL_KIND) name.takeWhile { it == '[' }.length else 0

    /** `enumValues<T>()`: the constants of the boxed enum class, as an array of [elements]. */
    fun MethodVisitor.enumConstants(elements: JvmInternalName, loadBoxed: MethodVisitor.() -> Unit) {
        loadBoxed()
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmTypes.CLASS,
            NES("getEnumConstants"),
            Descriptor("()[Ljava/lang/Object;"),
            false,
        )
        visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("[L$elements;"))
    }

    /**
     * `x as? T`: leaves `x` when it is an instance of the boxed class and null otherwise, then `checkcast`s to [bound]
     * (a bounded type parameter) so later bytecode keeps its static type. The stack holds the one value before and
     * after, as the placeholder `checkcast` it replaces did.
     */
    fun MethodVisitor.safeCast(bound: JvmInternalName, loadBoxed: MethodVisitor.() -> Unit) {
        val matched = Label()
        visitInsn(Opcode.DUP)
        loadBoxed()
        visitInsn(Opcode.SWAP)
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmTypes.CLASS,
            NES("isInstance"),
            JvmNames.OBJECT_TO_BOOLEAN_DESCRIPTOR,
            false,
        )
        visitJumpInsn(Opcode.IFNE, matched)
        visitInsn(Opcode.POP)
        visitInsn(Opcode.ACONST_NULL)
        visitLabel(matched)
        if (bound != JvmTypes.OBJECT) visitTypeInsn(Opcode.CHECKCAST, bound)
    }

    /**
     * The `KType` of a `typeOf` marker whose parameter has a `KType` in the local that [loadType] pushes. A nullable
     * marker (`typeOf<T?>()`) is the same type marked nullable, built with `Reflection.nullableTypeOf` from the
     * class and arguments of that type, which is what kotlinc compiles `typeOf<X?>()` to: the result is equal to it
     * whether or not kotlin-reflect is on the class path, and a type that is already nullable stays equal to itself.
     */
    fun MethodVisitor.typeOfValue(nullable: Boolean, loadType: MethodVisitor.() -> Unit) {
        loadType()
        if (!nullable) return
        classOfType()
        loadType()
        visitMethodInsn(
            Opcode.INVOKEINTERFACE,
            JvmTypes.KTYPE,
            NES("getArguments"),
            Descriptor("()Ljava/util/List;"),
            true,
        )
        visitInsn(Opcode.ICONST_0)
        visitTypeInsn(Opcode.ANEWARRAY, KTYPE_PROJECTION)
        visitMethodInsn(
            Opcode.INVOKEINTERFACE,
            JvmInternalName("java/util/List"),
            NES("toArray"),
            Descriptor("([Ljava/lang/Object;)[Ljava/lang/Object;"),
            true,
        )
        visitTypeInsn(Opcode.CHECKCAST, JvmInternalName("[Lkotlin/reflect/KTypeProjection;"))
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            REFLECTION,
            NES("nullableTypeOf"),
            Descriptor("(Ljava/lang/Class;[Lkotlin/reflect/KTypeProjection;)Lkotlin/reflect/KType;"),
            false,
        )
    }

    /**
     * Replaces the `KType` on the stack by the `Class` of its classifier, as `T::class.java` is for `T`
     * (the primitive class for `Int`): `((KClass) type.getClassifier()).getJavaClass()`.
     */
    fun MethodVisitor.classOfType() {
        visitMethodInsn(
            Opcode.INVOKEINTERFACE,
            JvmTypes.KTYPE,
            NES("getClassifier"),
            Descriptor("()Lkotlin/reflect/KClassifier;"),
            true,
        )
        visitTypeInsn(Opcode.CHECKCAST, KCLASS)
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            JVM_CLASS_MAPPING,
            NES("getJavaClass"),
            Descriptor("(Lkotlin/reflect/KClass;)Ljava/lang/Class;"),
            false,
        )
    }

    /**
     * The reified parameter a marker names: a cast, an is-check or a `typeOf` may name `T?`; the casts already let
     * null through, an is-check accepts it and the `KType` is made nullable. `-1` when the name is not a
     * reified parameter.
     */
    fun indexOfMarkerParameter(
        reified: List<NonEmptyString>,
        name: String,
        kind: Int
    ): Int {
        val rank = arrayRank(name, kind)
        val plain = if (rank == 0 && kind in NULLABLE_NAME_KINDS) name.removeSuffix("?") else name.drop(rank)
        return reified.indexOf(NES(plain))
    }
}
