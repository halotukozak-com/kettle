package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES

/** `halotukozak.kettle.runtime.Result[T]`, an opaque type over `Object`, for the `kotlin.Result<T>` [type]. */
internal fun rawResult(type: KTypeRef): Scala3TypeRef = Scala3TypeRef.Alias(
    NES("halotukozak.kettle.runtime"),
    NES("Result"),
    aliasExpansion = Scala3TypeRef.OBJECT,
    aliasModule = $$"Result$package",
    typeArguments = type.copy(abbreviation = null).toScala3().typeArguments,
)
