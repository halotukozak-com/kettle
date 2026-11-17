package halotukozak.kettle.coroutines

import scala.language.implicitConversions

/**
 * Opt-in `scala.Unit` to `kotlin.Unit.INSTANCE` implicit conversion, for classfile-read Kotlin signatures only.
 *
 * A library read from its classfile (mockk's `MockKDsl`, a plain Kotlin jar) exposes `kotlin.Unit` as a class
 * type whose only value is `kotlin.Unit.INSTANCE`. Derived signatures already map `kotlin.Unit` to
 * `scala.Unit`, so they do not need this. Use it with `import halotukozak.kettle.coroutines.unit.*` and
 * `scala.language.implicitConversions`.
 */
object unit:
  implicit def scalaUnitToKotlinUnit(unit: Unit): kotlin.Unit = kotlin.Unit.INSTANCE
