package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * Bare JVM member names of Scala's own synthesized `Product`/`Enum`/case-class runtime shape. Lives in
 * kettle-model -- upstream of both kettle-mapper (decides these names when synthesizing a [Scala3DefDef])
 * and kettle-tasty-emitter (emits the real bytecode for them) -- so the two depend on ONE literal instead
 * of two hand-synced copies.
 */
public object ScalaRuntimeMemberNames {
    public val APPLY: NonEmptyString = NES("apply")
    public val COPY: NonEmptyString = NES("copy")
    public val ORDINAL: NonEmptyString = NES("ordinal")
    public val VALUE_OF: NonEmptyString = NES("valueOf")
    public val TO_STRING: NonEmptyString = NES("toString")
    public val PRODUCT_ELEMENT: NonEmptyString = NES("productElement")
    public val FROM_PRODUCT: NonEmptyString = NES("fromProduct")

    /** The infix of a default getter's name: `copy$default$1` is the getter of `copy`'s first parameter. */
    public const val DEFAULT_GETTER_INFIX: String = $$"$default$"

    /** The JVM name of the default getter of the parameter at [parameterIndex] (0-based) of [method]. */
    public fun defaultGetterName(method: NonEmptyString, parameterIndex: Int): NonEmptyString =
        NES("$method$DEFAULT_GETTER_INFIX${parameterIndex + 1}")

    /** How scalac spells the empty package, also as a `private[...]` qualifier. */
    public val EMPTY_PACKAGE: NonEmptyString = NES("<empty>")
}
