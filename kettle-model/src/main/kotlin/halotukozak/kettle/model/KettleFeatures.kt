package halotukozak.kettle.model

/**
 * The optional parts of a derived Scala surface, switched per build.
 *
 * One instance travels the same way on every path that derives a surface: the Gradle `kettle { features { } }`
 * block renders it with [render], the compiler plugin and the consumer entry point read it back with [parse], and
 * the mapper receives the result. A new feature is a new field here and nothing else changes in the transport.
 *
 * @property curriedInline whether a Kotlin trailing-lambda function also gets the `inline` second-clause twin
 * (`body("c") { b => ... }`). The twin leaves no JVM method but adds one declaration per qualifying overload, which
 * is about 560 for kotlinx-html. It is off by default: next to a twin, a call that passes an explicitly typed
 * lambda by name after an omitted default no longer compiles.
 * @property suspendLambdaOverloads whether a Kotlin function with a `suspend (A) -> R` parameter also gets an
 * `inline` overload taking `A => Suspend[R]`, so `flow.map(_ * 2)` compiles next to the literal
 * `Function2[A, Continuation[R], Object]` form. It leaves no JVM method but adds one declaration per qualifying overload.
 * @property valueClassAnyVal whether a Kotlin `@JvmInline value class` of a supported shape is derived as a Scala
 * `AnyVal` class instead of an abstract class. The shape is a non-generic top-level class in a package outside
 * `kotlin`, with no supertype and an underlying value of a primitive type. A Scala caller then passes and returns it
 * unboxed, like Kotlin does. Every library whose signatures name such a class has to be derived with the same
 * setting, since each use site decides the class's representation from its Kotlin type alone. A member or position
 * that is not supported yet under this feature is refused with a diagnostic.
 */
public data class KettleFeatures(
    val curriedInline: Boolean = false,
    val suspendLambdaOverloads: Boolean = false,
    val valueClassAnyVal: Boolean = false,
) {
    /** `name=value` entries joined by commas, or an empty string when nothing differs from the defaults. */
    public fun render(): String = listOfNotNull(
        CURRIED_INLINE.takeIf { curriedInline != DEFAULT.curriedInline }?.let { "$it=$curriedInline" },
        SUSPEND_LAMBDA_OVERLOADS
            .takeIf { suspendLambdaOverloads != DEFAULT.suspendLambdaOverloads }
            ?.let { "$it=$suspendLambdaOverloads" },
        VALUE_CLASS_ANY_VAL.takeIf { valueClassAnyVal != DEFAULT.valueClassAnyVal }?.let { "$it=$valueClassAnyVal" },
    ).joinToString(",")

    companion {
        public const val CURRIED_INLINE: String = "curriedInline"
        public const val SUSPEND_LAMBDA_OVERLOADS: String = "suspendLambdaOverloads"
        public const val VALUE_CLASS_ANY_VAL: String = "valueClassAnyVal"

        public val DEFAULT: KettleFeatures = KettleFeatures()

        /** The inverse of [render]. Unknown names and non-boolean values fail loudly: a typo must not silently keep a default. */
        public fun parse(rendered: String): KettleFeatures = KettleFeatureOverrides.parse(rendered).applyTo(DEFAULT)
    }
}
