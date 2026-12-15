package halotukozak.kettle.runtime

import scala.quoted.*

// Macro bodies of the Int/Long to UInt/ULong conversions in conversions.scala. Like Kotlin, they accept only a
// non-negative integer literal; any other expression is a compile error.
object UnsignedConversionMacros:
  def uintFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.UInt] =
    requireNonNegativeLiteral(value, "Int", "UInt")
    '{ kotlin.toUInt($value)() }

  def ulongFromInt(value: Expr[Int])(using Quotes): Expr[kotlin.ULong] =
    requireNonNegativeLiteral(value, "Int", "ULong")
    '{ kotlin.toULong($value)() }

  def ulongFromLong(value: Expr[Long])(using Quotes): Expr[kotlin.ULong] =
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
