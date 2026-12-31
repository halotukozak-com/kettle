package halotukozak.kettle.util

/** The field descriptor of this class, e.g. `java/lang/Object` -> `Ljava/lang/Object;`. */
public fun JvmInternalName.asDescriptor(): Descriptor = Descriptor("L$this;")

/** JVM classes the derivation reads and emits against by name, spelled once. */
public object JvmTypes {
    public val OBJECT: JvmInternalName = JvmInternalName("java/lang/Object")
    public val CLASS: JvmInternalName = JvmInternalName("java/lang/Class")
    public val STRING: JvmInternalName = JvmInternalName("java/lang/String")
    public val VOID: JvmInternalName = JvmInternalName("java/lang/Void")
    public val METHOD_TYPE: JvmInternalName = JvmInternalName("java/lang/invoke/MethodType")
    public val STRING_CONCAT_FACTORY: JvmInternalName = JvmInternalName("java/lang/invoke/StringConcatFactory")
    public val SWITCH_BOOTSTRAPS: JvmInternalName = JvmInternalName("java/lang/runtime/SwitchBootstraps")
    public val SERIALIZABLE: JvmInternalName = JvmInternalName("java/io/Serializable")
    public val JAVA_UTIL_LIST: JvmInternalName = JvmInternalName("java/util/List")
    public val REFLECT_ARRAY: JvmInternalName = JvmInternalName("java/lang/reflect/Array")

    public val KOTLIN_UNIT: JvmInternalName = JvmInternalName("kotlin/Unit")
    public val KOTLIN_RESULT: JvmInternalName = JvmInternalName("kotlin/Result")
    public val KOTLIN_METADATA: JvmInternalName = JvmInternalName("kotlin/Metadata")
    public val KTYPE: JvmInternalName = JvmInternalName("kotlin/reflect/KType")
    public val KCLASS: JvmInternalName = JvmInternalName("kotlin/reflect/KClass")
    public val KCLASSIFIER: JvmInternalName = JvmInternalName("kotlin/reflect/KClassifier")
    public val KTYPE_PROJECTION: JvmInternalName = JvmInternalName("kotlin/reflect/KTypeProjection")
    public val REFLECTION: JvmInternalName = JvmInternalName("kotlin/jvm/internal/Reflection")
    public val JVM_CLASS_MAPPING: JvmInternalName = JvmInternalName("kotlin/jvm/JvmClassMappingKt")
    public val CONTINUATION: JvmInternalName = JvmInternalName("kotlin/coroutines/Continuation")
    public val INTRINSICS: JvmInternalName = JvmInternalName("kotlin/jvm/internal/Intrinsics")

    /** The prefix of the names of the interfaces kotlinc gives a function value, `Function0`, `Function1` and on. */
    public const val FUNCTION_VALUE_PREFIX: String = "kotlin/jvm/functions/Function"
    public val INLINE_MARKER: JvmInternalName = JvmInternalName("kotlin/jvm/internal/InlineMarker")
    public val DEFAULT_CONSTRUCTOR_MARKER: JvmInternalName =
        JvmInternalName("kotlin/jvm/internal/DefaultConstructorMarker")
    public const val COROUTINES_INTERNAL_PREFIX: String = "kotlin/coroutines/jvm/internal/"
    public val SUSPEND_LAMBDA: JvmInternalName = JvmInternalName("${COROUTINES_INTERNAL_PREFIX}SuspendLambda")
    public val CONTINUATION_IMPL: JvmInternalName = JvmInternalName("${COROUTINES_INTERNAL_PREFIX}ContinuationImpl")
    public val RESULT_KT: JvmInternalName = JvmInternalName("kotlin/ResultKt")
    public val ILLEGAL_STATE_EXCEPTION: JvmInternalName = JvmInternalName("java/lang/IllegalStateException")
    public val COROUTINE_INTRINSICS: JvmInternalName = JvmInternalName("kotlin/coroutines/intrinsics/IntrinsicsKt")

    public val SCALA_CLASS_TAG: JvmInternalName = JvmInternalName("scala/reflect/ClassTag")
    public val SCALA_PRODUCT: JvmInternalName = JvmInternalName("scala/Product")
    public val SCALA_BOXED_UNIT: JvmInternalName = JvmInternalName("scala/runtime/BoxedUnit")
    public val SCALA_NOTHING: JvmInternalName = JvmInternalName($$"scala/runtime/Nothing$")
    public val SCALA_NULL: JvmInternalName = JvmInternalName($$"scala/runtime/Null$")

    public val OBJECT_DESCRIPTOR: Descriptor = OBJECT.asDescriptor()
    public val VOID_DESCRIPTOR: Descriptor = VOID.asDescriptor()
    public val KOTLIN_UNIT_DESCRIPTOR: Descriptor = KOTLIN_UNIT.asDescriptor()
    public val SCALA_BOXED_UNIT_DESCRIPTOR: Descriptor = SCALA_BOXED_UNIT.asDescriptor()
    public val SCALA_NOTHING_DESCRIPTOR: Descriptor = SCALA_NOTHING.asDescriptor()
    public val SCALA_NULL_DESCRIPTOR: Descriptor = SCALA_NULL.asDescriptor()
    public val CLASS_DESCRIPTOR: Descriptor = CLASS.asDescriptor()
    public val SCALA_CLASS_TAG_DESCRIPTOR: Descriptor = SCALA_CLASS_TAG.asDescriptor()
    public val STRING_DESCRIPTOR: Descriptor = STRING.asDescriptor()
    public val KTYPE_DESCRIPTOR: Descriptor = KTYPE.asDescriptor()
    public val CONTINUATION_DESCRIPTOR: Descriptor = CONTINUATION.asDescriptor()
    public val KOTLIN_METADATA_DESCRIPTOR: Descriptor = KOTLIN_METADATA.asDescriptor()

    /** The end of a suspend function's descriptor, as a string for `endsWith`: its `Continuation` parameter and the `Object` return. */
    public val SUSPEND_DESCRIPTOR_TAIL: String = "$CONTINUATION_DESCRIPTOR)$OBJECT_DESCRIPTOR"

    /** The primitive `void` descriptor, valid only as a method return type. */
    public val VOID_PRIMITIVE: Descriptor = Descriptor("V")

    /** The two scalac bottom-type classes, which a kotlinc-compiled host erases to `java.lang.Void`. */
    public val SCALA_NOTHING_DESCRIPTORS: Set<Descriptor> = setOf(SCALA_NOTHING_DESCRIPTOR, SCALA_NULL_DESCRIPTOR)
}
