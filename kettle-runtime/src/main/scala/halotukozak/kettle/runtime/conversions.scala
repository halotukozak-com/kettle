package halotukozak.kettle.runtime

import scala.annotation.unused
import scala.language.implicitConversions
import scala.quoted.*
import scala.util.NotGiven

implicit def kotlinUnitToScala[T](unit: kotlin.Unit.type | T): Unit | T = (unit: Any) match
  case _: kotlin.Unit.type => ()
  case other => other.asInstanceOf[T]

implicit def scalaUnitToKotlin[T](unit: Unit | T): kotlin.Unit.type | T =
  if unit == () then kotlin.Unit else unit.asInstanceOf[T]

implicit def scalaUnitValueToKotlin(@unused unit: Unit): kotlin.Unit.type = kotlin.Unit

// Int and Long literals to the unsigned types, checked while compiling. Like Kotlin, only a literal that fits the
// target converts; a variable, any other expression or an out-of-range literal is a compile error.
inline implicit def intToUByte(inline value: Int): kotlin.UByte = ${ ubyteFromInt('value) }

inline implicit def intToUShort(inline value: Int): kotlin.UShort = ${ ushortFromInt('value) }

inline implicit def intToUInt(inline value: Int): kotlin.UInt = ${ uintFromInt('value) }

inline implicit def intToULong(inline value: Int): kotlin.ULong = ${ ulongFromInt('value) }

inline implicit def longToULong(inline value: Long): kotlin.ULong = ${ ulongFromLong('value) }

// Macro bodies of the conversions above.
private def ubyteFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.UByte] =
  requireLiteralInRange(value, "Int", "UByte", 0, 255)
  '{ kotlin.toUByte($value)() }

private def ushortFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.UShort] =
  requireLiteralInRange(value, "Int", "UShort", 0, 65535)
  '{ kotlin.toUShort($value)() }

private def uintFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.UInt] =
  requireNonNegativeLiteral(value, "Int", "UInt")
  '{ kotlin.toUInt($value)() }

private def ulongFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.ULong] =
  requireNonNegativeLiteral(value, "Int", "ULong")
  '{ kotlin.toULong($value)() }

private def ulongFromLong(value: Expr[Long])(using Quotes): Expr[kotlin.ULong] =
  requireNonNegativeLiteral(value, "Long", "ULong")
  '{ kotlin.toULong($value)() }

private def requireLiteralInRange(
  value: Expr[Int],
  source: String,
  target: String,
  min: Int,
  max: Int,
)(using Quotes,
): Unit =
  import quotes.reflect.report
  value.value match
    case None =>
      report.errorAndAbort(
        s"Only a literal converts to $target, as in Kotlin. Convert the value explicitly with kotlin.to$target(value)()",
      )
    case Some(literal) if literal < min || literal > max =>
      report.errorAndAbort(s"The $source literal ${literal.toString} does not fit $target")
    case Some(_) => ()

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
      report.errorAndAbort(s"The $source literal ${literal.toString} does not fit $target")
    case Some(_) => ()

implicit def scalaFunction0ToKotlin[R](f: () => R): kotlin.jvm.functions.Function0[R] = () => f()

implicit def scalaFunction1ToKotlin[A, R](f: A => R): kotlin.jvm.functions.Function1[A, R] = a => f(a)

implicit def scalaFunction0DiscardingToKotlin[R](f: () => R)(using NotGiven[R =:= Unit])
  : kotlin.jvm.functions.Function0[Unit] = () =>
  val _ = f()
  ()

implicit def scalaFunction1DiscardingToKotlin[A, R](f: A => R)(using NotGiven[R =:= Unit])
  : kotlin.jvm.functions.Function1[A, Unit] = a =>
  val _ = f(a)
  ()

implicit def scalaFunction2DiscardingToKotlin[A, B, R](f: (A, B) => R)(using NotGiven[R =:= Unit])
  : kotlin.jvm.functions.Function2[A, B, Unit] = (a, b) =>
  val _ = f(a, b)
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

implicit def kotlinFunction0ToScala[R](
  f: kotlin.jvm.functions.Function0[R],
): () => R = () => f.invoke()

implicit def kotlinUnitFunction0ToScala(
  f: kotlin.jvm.functions.Function0[kotlin.Unit.type],
): () => Unit = () => { val _ = f.invoke(); () }

implicit def kotlinFunction1ToScala[A1, R](
  f: kotlin.jvm.functions.Function1[A1, R],
): A1 => R = a1 => f.invoke(a1)

implicit def kotlinUnitFunction1ToScala[A1](
  f: kotlin.jvm.functions.Function1[A1, kotlin.Unit.type],
): A1 => Unit = a1 => { val _ = f.invoke(a1); () }

implicit def kotlinFunction2ToScala[A1, A2, R](
  f: kotlin.jvm.functions.Function2[A1, A2, R],
): (A1, A2) => R = (a1, a2) => f.invoke(a1, a2)

implicit def kotlinUnitFunction2ToScala[A1, A2](
  f: kotlin.jvm.functions.Function2[A1, A2, kotlin.Unit.type],
): (A1, A2) => Unit = (a1, a2) => { val _ = f.invoke(a1, a2); () }

implicit def kotlinFunction3ToScala[A1, A2, A3, R](
  f: kotlin.jvm.functions.Function3[A1, A2, A3, R],
): (A1, A2, A3) => R = (a1, a2, a3) => f.invoke(a1, a2, a3)

implicit def kotlinUnitFunction3ToScala[A1, A2, A3](
  f: kotlin.jvm.functions.Function3[A1, A2, A3, kotlin.Unit.type],
): (A1, A2, A3) => Unit = (a1, a2, a3) => { val _ = f.invoke(a1, a2, a3); () }

implicit def kotlinFunction4ToScala[A1, A2, A3, A4, R](
  f: kotlin.jvm.functions.Function4[A1, A2, A3, A4, R],
): (A1, A2, A3, A4) => R = (a1, a2, a3, a4) => f.invoke(a1, a2, a3, a4)

implicit def kotlinUnitFunction4ToScala[A1, A2, A3, A4](
  f: kotlin.jvm.functions.Function4[A1, A2, A3, A4, kotlin.Unit.type],
): (A1, A2, A3, A4) => Unit = (a1, a2, a3, a4) => { val _ = f.invoke(a1, a2, a3, a4); () }

implicit def kotlinFunction5ToScala[A1, A2, A3, A4, A5, R](
  f: kotlin.jvm.functions.Function5[A1, A2, A3, A4, A5, R],
): (A1, A2, A3, A4, A5) => R = (a1, a2, a3, a4, a5) => f.invoke(a1, a2, a3, a4, a5)

implicit def kotlinUnitFunction5ToScala[A1, A2, A3, A4, A5](
  f: kotlin.jvm.functions.Function5[A1, A2, A3, A4, A5, kotlin.Unit.type],
): (A1, A2, A3, A4, A5) => Unit = (a1, a2, a3, a4, a5) => { val _ = f.invoke(a1, a2, a3, a4, a5); () }

implicit def kotlinFunction6ToScala[A1, A2, A3, A4, A5, A6, R](
  f: kotlin.jvm.functions.Function6[A1, A2, A3, A4, A5, A6, R],
): (A1, A2, A3, A4, A5, A6) => R = (a1, a2, a3, a4, a5, a6) => f.invoke(a1, a2, a3, a4, a5, a6)

implicit def kotlinUnitFunction6ToScala[A1, A2, A3, A4, A5, A6](
  f: kotlin.jvm.functions.Function6[A1, A2, A3, A4, A5, A6, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6) => Unit = (a1, a2, a3, a4, a5, a6) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6); () }

implicit def kotlinFunction7ToScala[A1, A2, A3, A4, A5, A6, A7, R](
  f: kotlin.jvm.functions.Function7[A1, A2, A3, A4, A5, A6, A7, R],
): (A1, A2, A3, A4, A5, A6, A7) => R = (a1, a2, a3, a4, a5, a6, a7) => f.invoke(a1, a2, a3, a4, a5, a6, a7)

implicit def kotlinUnitFunction7ToScala[A1, A2, A3, A4, A5, A6, A7](
  f: kotlin.jvm.functions.Function7[A1, A2, A3, A4, A5, A6, A7, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7) => Unit = (a1, a2, a3, a4, a5, a6, a7) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7); () }

implicit def kotlinFunction8ToScala[A1, A2, A3, A4, A5, A6, A7, A8, R](
  f: kotlin.jvm.functions.Function8[A1, A2, A3, A4, A5, A6, A7, A8, R],
): (A1, A2, A3, A4, A5, A6, A7, A8) => R = (a1, a2, a3, a4, a5, a6, a7, a8) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8)

implicit def kotlinUnitFunction8ToScala[A1, A2, A3, A4, A5, A6, A7, A8](
  f: kotlin.jvm.functions.Function8[A1, A2, A3, A4, A5, A6, A7, A8, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8) => Unit = (a1, a2, a3, a4, a5, a6, a7, a8) => {
  val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8); ()
}

implicit def kotlinFunction9ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, R](
  f: kotlin.jvm.functions.Function9[A1, A2, A3, A4, A5, A6, A7, A8, A9, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9) => R = (a1, a2, a3, a4, a5, a6, a7, a8, a9) =>
  f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9)

implicit def kotlinUnitFunction9ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9](
  f: kotlin.jvm.functions.Function9[A1, A2, A3, A4, A5, A6, A7, A8, A9, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9) => Unit = (a1, a2, a3, a4, a5, a6, a7, a8, a9) => {
  val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9); ()
}

implicit def kotlinFunction10ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, R](
  f: kotlin.jvm.functions.Function10[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10) => R = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10) =>
  f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10)

implicit def kotlinUnitFunction10ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10](
  f: kotlin.jvm.functions.Function10[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10) => Unit = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10) => {
  val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10); ()
}

implicit def kotlinFunction11ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, R](
  f: kotlin.jvm.functions.Function11[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11) => R = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11) =>
  f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11)

implicit def kotlinUnitFunction11ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11](
  f: kotlin.jvm.functions.Function11[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11) => Unit = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11) => {
  val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11); ()
}

implicit def kotlinFunction12ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, R](
  f: kotlin.jvm.functions.Function12[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12) => R = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12) =>
  f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12)

implicit def kotlinUnitFunction12ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12](
  f: kotlin.jvm.functions.Function12[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12) => Unit = (a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12) =>
  { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12); () }

implicit def kotlinFunction13ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, R](
  f: kotlin.jvm.functions.Function13[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13) => R = (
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
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13)

implicit def kotlinUnitFunction13ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13](
  f: kotlin.jvm.functions.Function13[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13) => Unit = (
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
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13); () }

implicit def kotlinFunction14ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, R](
  f: kotlin.jvm.functions.Function14[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14) => R = (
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
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14)

implicit def kotlinUnitFunction14ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14](
  f: kotlin.jvm.functions.Function14[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14) => Unit = (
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
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14); () }

implicit def kotlinFunction15ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, R](
  f: kotlin.jvm.functions.Function15[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15) => R = (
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
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15)

implicit def kotlinUnitFunction15ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15](
  f: kotlin.jvm.functions.Function15[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, kotlin.Unit.type],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15) => Unit = (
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
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15); () }

implicit def kotlinFunction16ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, R](
  f: kotlin.jvm.functions.Function16[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16) => R = (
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
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16)

implicit def kotlinUnitFunction16ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16](
  f: kotlin.jvm.functions.Function16[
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
    kotlin.Unit.type,
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16) => Unit = (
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
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16); () }

implicit def kotlinFunction17ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, R](
  f: kotlin.jvm.functions.Function17[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17) => R = (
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
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17)

implicit def kotlinUnitFunction17ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17](
  f: kotlin.jvm.functions.Function17[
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
    kotlin.Unit.type,
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17) => Unit = (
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
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17); () }

implicit def kotlinFunction18ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, R](
  f: kotlin.jvm.functions.Function18[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, R],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18) => R = (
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
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18)

implicit def kotlinUnitFunction18ToScala[A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18](
  f: kotlin.jvm.functions.Function18[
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
    kotlin.Unit.type,
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18) => Unit = (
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
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18); () }

implicit def kotlinFunction19ToScala[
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
  f: kotlin.jvm.functions.Function19[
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
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19) => R = (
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
  a19,
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19)

implicit def kotlinUnitFunction19ToScala[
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
](
  f: kotlin.jvm.functions.Function19[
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
    kotlin.Unit.type,
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19) => Unit = (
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
  a19,
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19); () }

implicit def kotlinFunction20ToScala[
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
  f: kotlin.jvm.functions.Function20[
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
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20) => R = (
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
  a19,
  a20,
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20)

implicit def kotlinUnitFunction20ToScala[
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
](
  f: kotlin.jvm.functions.Function20[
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
    kotlin.Unit.type,
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20) => Unit = (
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
  a19,
  a20,
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20); () }

implicit def kotlinFunction21ToScala[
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
  f: kotlin.jvm.functions.Function21[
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
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20, A21) => R = (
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
  a19,
  a20,
  a21,
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21)

implicit def kotlinUnitFunction21ToScala[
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
](
  f: kotlin.jvm.functions.Function21[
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
    kotlin.Unit.type,
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20, A21) => Unit = (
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
  a19,
  a20,
  a21,
) => { val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21); () }

implicit def kotlinFunction22ToScala[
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
  f: kotlin.jvm.functions.Function22[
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
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20, A21, A22) => R = (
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
  a19,
  a20,
  a21,
  a22,
) => f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21, a22)

implicit def kotlinUnitFunction22ToScala[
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
](
  f: kotlin.jvm.functions.Function22[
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
    kotlin.Unit.type,
  ],
): (A1, A2, A3, A4, A5, A6, A7, A8, A9, A10, A11, A12, A13, A14, A15, A16, A17, A18, A19, A20, A21, A22) => Unit = (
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
  a19,
  a20,
  a21,
  a22,
) => {
  val _ = f.invoke(a1, a2, a3, a4, a5, a6, a7, a8, a9, a10, a11, a12, a13, a14, a15, a16, a17, a18, a19, a20, a21, a22); ()
}
