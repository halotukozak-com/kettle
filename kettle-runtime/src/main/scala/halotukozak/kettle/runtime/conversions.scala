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

implicit def scalaFunction0DiscardingToKotlin(f: () => Any): kotlin.jvm.functions.Function0[Unit] = () =>
  f()
  ()

implicit def scalaFunction1DiscardingToKotlin[A](f: A => Any): kotlin.jvm.functions.Function1[A, Unit] =
  a =>
    f(a)
    ()

implicit def scalaFunction2DiscardingToKotlin[A, B](
  f: (A, B) => Any,
): kotlin.jvm.functions.Function2[A, B, Unit] = (a, b) =>
  f(a, b)
  ()

implicit def scalaFunction2ToKotlin[A, B, R](f: (A, B) => R): kotlin.jvm.functions.Function2[A, B, R] =
  (a, b) => f(a, b)

implicit def scalaFunction3ToKotlin[A, B, C, R](f: (A, B, C) => R): kotlin.jvm.functions.Function3[A, B, C, R] =
  (a, b, c) => f(a, b, c)

implicit def scalaFunction4ToKotlin[A, B, C, D, R](
  f: (A, B, C, D) => R,
): kotlin.jvm.functions.Function4[A, B, C, D, R] = (a, b, c, d) => f(a, b, c, d)

implicit def scalaFunction5ToKotlin[A1, A2, A3, A4, A5, R](
  f: (A1, A2, A3, A4, A5) => R,
): kotlin.jvm.functions.Function5[A1, A2, A3, A4, A5, R] = (a1, a2, a3, a4, a5) => f(a1, a2, a3, a4, a5)

implicit def scalaFunction6ToKotlin[A1, A2, A3, A4, A5, A6, R](
  f: (A1, A2, A3, A4, A5, A6) => R,
): kotlin.jvm.functions.Function6[A1, A2, A3, A4, A5, A6, R] = (a1, a2, a3, a4, a5, a6) => f(a1, a2, a3, a4, a5, a6)

implicit def scalaFunction7ToKotlin[A1, A2, A3, A4, A5, A6, A7, R](
  f: (A1, A2, A3, A4, A5, A6, A7) => R,
): kotlin.jvm.functions.Function7[A1, A2, A3, A4, A5, A6, A7, R] = (a1, a2, a3, a4, a5, a6, a7) =>
  f(a1, a2, a3, a4, a5, a6, a7)

implicit def scalaFunction8ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8) => R,
): kotlin.jvm.functions.Function8[A1, A2, A3, A4, A5, A6, A7, A8, R] = (a1, a2, a3, a4, a5, a6, a7, a8) =>
  f(a1, a2, a3, a4, a5, a6, a7, a8)

implicit def scalaFunction9ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9) => R,
): kotlin.jvm.functions.Function9[A1, A2, A3, A4, A5, A6, A7, A8, A9, R] = (a1, a2, a3, a4, a5, a6, a7, a8, a9) =>
  f(a1, a2, a3, a4, a5, a6, a7, a8, a9)

implicit def scalaFunction10ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10) => R,
): kotlin.jvm.functions.Function10[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10)

implicit def scalaFunction11ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11) => R,
): kotlin.jvm.functions.Function11[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11)

implicit def scalaFunction12ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12) => R,
): kotlin.jvm.functions.Function12[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
  a12,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12)

implicit def scalaFunction13ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13) => R,
): kotlin.jvm.functions.Function13[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
  a12,
  a13,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13)

implicit def scalaFunction14ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14) => R,
): kotlin.jvm.functions.Function14[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
  a12,
  a13,
  a14,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14)

implicit def scalaFunction15ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15) => R,
): kotlin.jvm.functions.Function15[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
  a12,
  a13,
  a14,
  a15,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15)

implicit def scalaFunction16ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16) => R,
): kotlin.jvm.functions.Function16[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
  a12,
  a13,
  a14,
  a15,
  a16,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16)

implicit def scalaFunction17ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17) => R,
): kotlin.jvm.functions.Function17[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
  a12,
  a13,
  a14,
  a15,
  a16,
  a17,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17)

implicit def scalaFunction18ToKotlin[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, R](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18) => R,
): kotlin.jvm.functions.Function18[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, R] = (
  a1,
  a2,
  a3,
  a4,
  a5,
  a6,
  a7,
  a8,
  a9,
  a10,
  a11,
  a12,
  a13,
  a14,
  a15,
  a16,
  a17,
  a18,
) => f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18)

implicit def scalaFunction19ToKotlin[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  R,
](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19) => R,
): kotlin.jvm.functions.Function19[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  R,
] = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19) =>
  f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19)

implicit def scalaFunction20ToKotlin[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  A20,
  R,
](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20) => R,
): kotlin.jvm.functions.Function20[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  A20,
  R,
] = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20) =>
  f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20)

implicit def scalaFunction21ToKotlin[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  A20,
  A21,
  R,
](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20, A21) => R,
): kotlin.jvm.functions.Function21[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  A20,
  A21,
  R,
] = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21) =>
  f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21)

implicit def scalaFunction22ToKotlin[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  A20,
  A21,
  A22,
  R,
](
  f: (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20, A21, A22) => R,
): kotlin.jvm.functions.Function22[
  A1,
  A2,
  A3,
  A4,
  A5,
  A6,
  A7,
  A8,
  A9,
  A10,
  A11,
  A12,
  A13,
  A14,
  A15,
  A16,
  A17,
  A18,
  A19,
  A20,
  A21,
  A22,
  R,
] = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21, a22) =>
  f(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21, a22)
