package halotukozak.kettle.util

/** JVM member names and descriptors so common across runtime backing emission that spelling them out
 *  as a fresh string literal at each call site would be pure repetition, never a meaningful variation. */
public object JvmNames {
    /** The real JVM name of a static initializer, `<clinit>`. */
    public val CLINIT: NonEmptyString = NES("<clinit>")

    /** The real JVM name of a constructor, `<init>`. */
    public val CONSTRUCTOR: NonEmptyString = NES("<init>")

    /** The conventional field name of a Kotlin `object`'s own singleton instance. */
    public val INSTANCE: NonEmptyString = NES("INSTANCE")

    /** The real JVM field name a Scala 3 module class (`Foo$`) exposes its singleton through. */
    public val MODULE_FIELD: NonEmptyString = NES("MODULE$")

    /** A no-argument, `void`-returning method descriptor, e.g. a default constructor's. */
    public val NO_ARG_VOID_DESCRIPTOR: Descriptor = Descriptor("()V")

    /** kotlinc's own static factory for a boxed value class / `kotlin.Result`, e.g. `Result.box-impl`. */
    public val BOX_IMPL: NonEmptyString = NES("box-impl")

    /** kotlinc's static factory of a value class that runs its `init` blocks and returns the underlying value. */
    public val CONSTRUCTOR_IMPL: NonEmptyString = NES("constructor-impl")

    /** kotlinc's own instance unboxing method for a boxed value class / `kotlin.Result`. */
    public val UNBOX_IMPL: NonEmptyString = NES("unbox-impl")

    /** `Class.isInstance`, the test a reified `is T` becomes once the type is a `Class` argument. */
    public val IS_INSTANCE: NonEmptyString = NES("isInstance")

    /** `ClassTag.runtimeClass`, which may be a primitive class. */
    public val RUNTIME_CLASS: NonEmptyString = NES("runtimeClass")

    /** The `MethodType` calls that turn a primitive class into its box, whose `isInstance` accepts boxed values. */
    public val METHOD_TYPE_FACTORY: NonEmptyString = NES("methodType")
    public val WRAP: NonEmptyString = NES("wrap")
    public val RETURN_TYPE: NonEmptyString = NES("returnType")
    public val CLASS_TO_METHOD_TYPE_DESCRIPTOR: Descriptor =
        Descriptor("(Ljava/lang/Class;)Ljava/lang/invoke/MethodType;")
    public val NO_ARG_METHOD_TYPE_DESCRIPTOR: Descriptor = Descriptor("()Ljava/lang/invoke/MethodType;")

    /** The members that turn evidence into the class a reified operation tests against or builds from. */
    public val CAST: NonEmptyString = NES("cast")
    public val GET_CLASS: NonEmptyString = NES("getClass")
    public val NEW_INSTANCE: NonEmptyString = NES("newInstance")
    public val IS_MARKED_NULLABLE: NonEmptyString = NES("isMarkedNullable")
    public val GET_CLASSIFIER: NonEmptyString = NES("getClassifier")
    public val GET_JAVA_CLASS: NonEmptyString = NES("getJavaClass")
    public val GET_ARGUMENTS: NonEmptyString = NES("getArguments")
    public val TO_ARRAY: NonEmptyString = NES("toArray")
    public val NULLABLE_TYPE_OF: NonEmptyString = NES("nullableTypeOf")
    public val TYPE_OF: NonEmptyString = NES("typeOf")
    public val GET_ENUM_CONSTANTS: NonEmptyString = NES("getEnumConstants")

    /** The method of a coroutine continuation that kotlinc's state machine re-enters on a resumption. */
    public val INVOKE_SUSPEND: NonEmptyString = NES("invokeSuspend")

    /** The marker call kotlinc leaves in front of each reified operation of an inline function body. */
    public val REIFIED_OPERATION_MARKER: NonEmptyString = NES("reifiedOperationMarker")

    /** The call kotlinc puts before instantiating a class whose reified type parameters the inliner must rewrite. */
    public val NEED_CLASS_REIFICATION: NonEmptyString = NES("needClassReification")

    /** `InlineMarker.mark`, which kotlinc brackets each suspension point of an inline suspend function with. */
    public val INLINE_MARK: NonEmptyString = NES("mark")
    public val INT_TO_VOID_DESCRIPTOR: Descriptor = Descriptor("(I)V")

    /** The marker calls kotlinc brackets a duplicated `finally` block with, inside `InlineMarker`. */
    public val FINALLY_START: NonEmptyString = NES("finallyStart")
    public val FINALLY_END: NonEmptyString = NES("finallyEnd")

    /** The fields of a coroutine continuation class: the resumption result and the state machine label. */
    public val CONTINUATION_RESULT_FIELD: NonEmptyString = NES("result")
    public val CONTINUATION_LABEL_FIELD: NonEmptyString = NES("label")

    /** The field a continuation keeps the instance a suspend method belongs to in, as kotlinc names it. */
    public val OUTER_INSTANCE_FIELD: NonEmptyString = NES("this\$0")

    public val OBJECT_TO_BOOLEAN_DESCRIPTOR: Descriptor = Descriptor("(Ljava/lang/Object;)Z")

    public val NO_ARG_CLASS_DESCRIPTOR: Descriptor = Descriptor("()Ljava/lang/Class;")

    public val NO_ARG_STRING_DESCRIPTOR: Descriptor = Descriptor("()Ljava/lang/String;")

    public val NO_ARG_OBJECT_DESCRIPTOR: Descriptor = Descriptor("()Ljava/lang/Object;")

    public val NO_ARG_OBJECT_ARRAY_DESCRIPTOR: Descriptor = Descriptor("()[Ljava/lang/Object;")

    public val NO_ARG_INT_DESCRIPTOR: Descriptor = Descriptor("()I")

    public val INT_TO_OBJECT_DESCRIPTOR: Descriptor = Descriptor("(I)Ljava/lang/Object;")

    public val TWO_STRINGS_TO_VOID_DESCRIPTOR: Descriptor = Descriptor("(Ljava/lang/String;Ljava/lang/String;)V")

    public val OBJECT_TO_INT_DESCRIPTOR: Descriptor = Descriptor("(Ljava/lang/Object;)I")

    public val CLASS_TO_OBJECT_DESCRIPTOR: Descriptor = Descriptor("(Ljava/lang/Class;)Ljava/lang/Object;")

    public val INT_TO_STRING_DESCRIPTOR: Descriptor = Descriptor("(I)Ljava/lang/String;")

    public val NO_ARG_BOOLEAN_DESCRIPTOR: Descriptor = Descriptor("()Z")

    public val NO_ARG_ITERATOR_DESCRIPTOR: Descriptor = Descriptor("()Lscala/collection/Iterator;")
}
