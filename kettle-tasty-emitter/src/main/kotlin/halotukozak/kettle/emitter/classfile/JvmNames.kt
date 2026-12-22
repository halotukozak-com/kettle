package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/** JVM member names and descriptors so common across runtime backing emission that spelling them out
 *  as a fresh string literal at each call site would be pure repetition, never a meaningful variation. */
internal object JvmNames {
    /** The real JVM name of a static initializer, `<clinit>`. */
    internal val CLINIT: NonEmptyString = NES("<clinit>")

    /** The conventional field name of a Kotlin `object`'s own singleton instance. */
    internal val INSTANCE: NonEmptyString = NES("INSTANCE")

    /** The real JVM field name a Scala 3 module class (`Foo$`) exposes its singleton through. */
    internal val MODULE_FIELD: NonEmptyString = NES("MODULE$")

    /** A no-argument, `void`-returning method descriptor, e.g. a default constructor's. */
    internal val NO_ARG_VOID_DESCRIPTOR: Descriptor = Descriptor("()V")

    /** kotlinc's own static factory for a boxed value class / `kotlin.Result`, e.g. `Result.box-impl`. */
    internal val BOX_IMPL: NonEmptyString = NES("box-impl")

    /** kotlinc's static factory of a value class that runs its `init` blocks and returns the underlying value. */
    internal val CONSTRUCTOR_IMPL: NonEmptyString = NES("constructor-impl")

    /** kotlinc's own instance unboxing method for a boxed value class / `kotlin.Result`. */
    internal val UNBOX_IMPL: NonEmptyString = NES("unbox-impl")
}
