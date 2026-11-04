package dev.kettle.emitter.classfile

import dev.kettle.util.Name

/** JVM member names and descriptors so common across runtime backing emission that spelling them out
 *  as a fresh string literal at each call site would be pure repetition, never a meaningful variation. */
object JvmNames {
    /** The real JVM name of a static initializer, `<clinit>`. */
    val CLINIT: Name = Name("<clinit>")

    /** The conventional field name of a Kotlin `object`'s own singleton instance. */
    val INSTANCE: Name = Name("INSTANCE")

    /** The real JVM field name a Scala 3 module class (`Foo$`) exposes its singleton through. */
    val MODULE_FIELD: Name = Name("MODULE$")

    /** A no-argument, `void`-returning method descriptor, e.g. a default constructor's. */
    val NO_ARG_VOID_DESCRIPTOR: Name = Name("()V")

    /** kotlinc's own static factory for a boxed value class / `kotlin.Result`, e.g. `Result.box-impl`. */
    val BOX_IMPL: Name = Name("box-impl")

    /** kotlinc's own instance unboxing method for a boxed value class / `kotlin.Result`. */
    val UNBOX_IMPL: Name = Name("unbox-impl")
}
