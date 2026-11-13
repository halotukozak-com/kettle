package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * Bare JVM member names of Scala's own synthesized `Product`/`Enum`/case-class runtime shape. Lives in
 * kettle-model -- upstream of both kettle-mapper (decides these names when synthesizing a [Scala3DefDef])
 * and kettle-tasty-emitter (emits the real bytecode for them) -- so the two depend on ONE literal instead
 * of two hand-synced copies.
 */
object ScalaRuntimeMemberNames {
    val APPLY: NonEmptyString = NES("apply")
    val COPY: NonEmptyString = NES("copy")
    val ORDINAL: NonEmptyString = NES("ordinal")
    val VALUE_OF: NonEmptyString = NES("valueOf")
    val TO_STRING: NonEmptyString = NES("toString")
    val PRODUCT_ELEMENT: NonEmptyString = NES("productElement")
    val FROM_PRODUCT: NonEmptyString = NES("fromProduct")
}
