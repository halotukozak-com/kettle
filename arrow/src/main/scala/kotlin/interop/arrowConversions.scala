package kotlin.interop

import scala.annotation.targetName
import scala.language.implicitConversions

object arrowConversions:

  // ── Arrow Either ↔ Scala Either ────────────────────────

  @targetName("arrowEitherToScala")
  given [A, B] => Conversion[arrow.core.Either[A, B], scala.Either[A, B]] = e =>
    e.fold[scala.Either[A, B]](a => scala.Left(a), b => scala.Right(b))

  @targetName("scalaEitherToArrow")
  given [A, B] => Conversion[scala.Either[A, B], arrow.core.Either[A, B]] = {
    case scala.Right(v) => new arrow.core.Either.Right(v).asInstanceOf[arrow.core.Either[A, B]]
    case scala.Left(v) => new arrow.core.Either.Left(v).asInstanceOf[arrow.core.Either[A, B]]
  }

  // ── Arrow Option ↔ Scala Option ────────────────────────

  @targetName("arrowOptionToScala")
  given [A] => Conversion[arrow.core.Option[A], scala.Option[A]] = o =>
    o.fold[scala.Option[A]](() => scala.None, a => scala.Some(a))

  @targetName("scalaOptionToArrow")
  given [A] => Conversion[scala.Option[A], arrow.core.Option[A]] = {
    case scala.Some(v) => arrow.core.Option.fromNullable(v)
    case scala.None => arrow.core.Option.fromNullable(null.asInstanceOf[A])
  }

  // ── Extension methods ──────────────────────────────────

  extension [A, B](e: arrow.core.Either[A, B])
    def toScalaEither: scala.Either[A, B] =
      e.fold[scala.Either[A, B]](a => scala.Left(a), b => scala.Right(b))

  extension [A, B](e: scala.Either[A, B])
    def toArrow: arrow.core.Either[A, B] = e match
      case scala.Right(v) => new arrow.core.Either.Right(v).asInstanceOf[arrow.core.Either[A, B]]
      case scala.Left(v) => new arrow.core.Either.Left(v).asInstanceOf[arrow.core.Either[A, B]]

  extension [A](o: arrow.core.Option[A])
    def toScalaOption: scala.Option[A] =
      o.fold[scala.Option[A]](() => scala.None, a => scala.Some(a))

  extension [A](o: scala.Option[A])
    def toArrow: arrow.core.Option[A] = o match
      case scala.Some(v) => arrow.core.Option.fromNullable(v)
      case scala.None => arrow.core.Option.fromNullable(null.asInstanceOf[A])
