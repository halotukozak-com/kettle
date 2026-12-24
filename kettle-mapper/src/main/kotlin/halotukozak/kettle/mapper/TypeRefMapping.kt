package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3In
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.scala3.Scala3TypeRef

/** [Scala3TypeMapping.toScala3In] with the companion-hosted names this mapper has registered so far. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.toScala3(): Scala3TypeRef = toScala3In(mapper.companionHostedNames)
