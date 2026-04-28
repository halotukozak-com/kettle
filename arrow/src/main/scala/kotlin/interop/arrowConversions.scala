package kotlin.interop

import arrow.core

import scala.language.implicitConversions

object arrowConversions:

  // ── Arrow Either ↔ Scala Either ────────────────────────

  given [A, B] => KotlinScalaConversion[scala.Either[A, B], arrow.core.Either[A, B]] = new:
    extension (k: Either[A, B])
      override def toKotlin: core.Either[A, B] = k
        .fold(core.Either.Left(_), core.Either.Right(_))
        .asInstanceOf[arrow.core.Either[A, B]]

    extension (s: core.Either[A, B])
      override def toScala: scala.Either[A, B] = s.fold[Either[A, B]](scala.Left(_), scala.Right(_))

  // ── Arrow Option ↔ Scala Option ────────────────────────

  given [A, B] => KotlinScalaConversion[scala.Option[A], arrow.core.Option[A]] = new:
    extension (k: Option[A])
      override def toKotlin: core.Option[A] =
        k.fold(core.None.INSTANCE)(core.Option.fromNullable).asInstanceOf[core.Option[A]]

    extension (s: core.Option[A]) override def toScala: Option[A] = s.fold[Option[A]](() => None, scala.Some(_))
