package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/** JVM member names and descriptors so common across runtime backing emission that spelling them out
 *  as a fresh string literal at each call site would be pure repetition, never a meaningful variation. */
object JvmNames {
    /** The real JVM name of a static initializer, `<clinit>`. */
    val CLINIT: NonEmptyString = NES("<clinit>")

    /** The conventional field name of a Kotlin `object`'s own singleton instance. */
    val INSTANCE: NonEmptyString = NES("INSTANCE")

    /** The real JVM field name a Scala 3 module class (`Foo$`) exposes its singleton through. */
    val MODULE_FIELD: NonEmptyString = NES("MODULE$")

    /** A no-argument, `void`-returning method descriptor, e.g. a default constructor's. */
    val NO_ARG_VOID_DESCRIPTOR: Descriptor = Descriptor("()V")

    /** kotlinc's own static factory for a boxed value class / `kotlin.Result`, e.g. `Result.box-impl`. */
    val BOX_IMPL: NonEmptyString = NES("box-impl")

    /** kotlinc's own instance unboxing method for a boxed value class / `kotlin.Result`. */
    val UNBOX_IMPL: NonEmptyString = NES("unbox-impl")
}
