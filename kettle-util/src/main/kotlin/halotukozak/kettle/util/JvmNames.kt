package halotukozak.kettle.util

/** JVM member names and descriptors so common across runtime backing emission that spelling them out
 *  as a fresh string literal at each call site would be pure repetition, never a meaningful variation. */
public object JvmNames {
    /** The real JVM name of a static initializer, `<clinit>`. */
    public val CLINIT: NonEmptyString = NES("<clinit>")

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
}
