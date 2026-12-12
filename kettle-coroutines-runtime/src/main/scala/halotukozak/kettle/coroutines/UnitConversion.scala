package halotukozak.kettle.coroutines

import scala.language.implicitConversions

/**
 * Converts a `scala.Unit` value to `kotlin.Unit.INSTANCE` where a `kotlin.Unit` class type is expected.
 *
 * That only happens in classfile-read Kotlin signatures (mockk's `MockKDsl`, a plain Kotlin jar), which expose
 * `kotlin.Unit` as a class type whose only value is `kotlin.Unit.INSTANCE`. Derived signatures already map
 * `kotlin.Unit` to `scala.Unit`, so they do not need it. The conversions in `halotukozak.kettle.runtime` target
 * the singleton type `kotlin.Unit.type` and do not apply to the class type.
 */
implicit def scalaUnitToKotlinUnit(unit: Unit): kotlin.Unit = kotlin.Unit.INSTANCE
