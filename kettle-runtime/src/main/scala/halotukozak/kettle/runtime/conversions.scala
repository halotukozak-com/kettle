package halotukozak.kettle.runtime

import scala.language.implicitConversions
import scala.quoted.*

implicit def kotlinUnitToScala[T](unit: kotlin.Unit.type | T): Unit | T = (unit: Any) match
  case _: kotlin.Unit.type => ()
  case other => other.asInstanceOf[T]

implicit def scalaUnitToKotlin[T](unit: Unit | T): kotlin.Unit.type | T =
  if unit == () then kotlin.Unit else unit.asInstanceOf[T]

implicit def scalaUnitValueToKotlin(unit: Unit): kotlin.Unit.type = kotlin.Unit

// Int and Long literals to UInt and ULong, checked while compiling. Like Kotlin, only a non-negative literal
// converts; a variable, any other expression or a negative literal is a compile error.
inline implicit def intToUInt(inline value: Int): kotlin.UInt = ${ uintFromInt('value) }

inline implicit def intToULong(inline value: Int): kotlin.ULong = ${ ulongFromInt('value) }

inline implicit def longToULong(inline value: Long): kotlin.ULong = ${ ulongFromLong('value) }

// Macro bodies of the conversions above.
private def uintFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.UInt] =
  requireNonNegativeLiteral(value, "Int", "UInt")
  '{ kotlin.toUInt($value)() }

private def ulongFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.ULong] =
  requireNonNegativeLiteral(value, "Int", "ULong")
  '{ kotlin.toULong($value)() }

private def ulongFromLong(value: Expr[Long])(using Quotes): Expr[kotlin.ULong] =
  requireNonNegativeLiteral(value, "Long", "ULong")
  '{ kotlin.toULong($value)() }

private def requireNonNegativeLiteral[T](
  value: Expr[T],
  source: String,
  target: String,
)(using
  Quotes,
  FromExpr[T],
  Numeric[T],
): Unit =
  import quotes.reflect.report
  value.value match
    case None =>
      report.errorAndAbort(
        s"Only a literal converts to $target, as in Kotlin. Convert the value explicitly with kotlin.to$target(value)()",
      )
    case Some(literal) if Numeric[T].lt(literal, Numeric[T].zero) =>
      report.errorAndAbort(s"The $source literal $literal does not fit $target")
    case Some(_) => ()

implicit def scalaFunction0ToKotlin[R](f: () => R): kotlin.jvm.functions.Function0[R] = () => f()

implicit def scalaFunction1ToKotlin[A, R](f: A => R): kotlin.jvm.functions.Function1[A, R] = a => f(a)

implicit def scalaFunction2ToKotlin[A, B, R](f: (A, B) => R): kotlin.jvm.functions.Function2[A, B, R] =
  (a, b) => f(a, b)

implicit def scalaFunction3ToKotlin[A, B, C, R](f: (A, B, C) => R): kotlin.jvm.functions.Function3[A, B, C, R] =
  (a, b, c) => f(a, b, c)

implicit def scalaFunction4ToKotlin[A, B, C, D, R](
  f: (A, B, C, D) => R,
): kotlin.jvm.functions.Function4[A, B, C, D, R] = (a, b, c, d) => f(a, b, c, d)
