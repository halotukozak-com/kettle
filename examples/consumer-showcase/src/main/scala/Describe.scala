package kettle.consumer.showcase

import arrow.core.{Either, Ior}
import arrow.core.{Option as ArrowOption, Some as ArrowSome, None as ArrowNone}
import scala.language.implicitConversions

opaque type Described <: String = String

given [A: Describe]: Conversion[A, Described] = _.describe

extension (sc: StringContext)
  def describe(args: Described*): String = sc.s(args *)


// A tiny type class for the "convert one value to a display String" spots below, plus a describe"..."
// interpolator (via Described/Conversion) that applies it inline instead of pre-computing .describe vals.
trait Describe[A]:

  extension (a: A) def describe: String

object Describe:

  given describeIor: Describe[Ior[String, Int]] with
    extension (i: Ior[String, Int])
      def describe: String = i match
        case Ior.Left(note) => "Left(" + note + ")"
        case Ior.Right(total) => "Right(" + total + ")"
        case Ior.Both(note, total) => "Both(" + note + "," + total + ")"

  given describeBodyMode: Describe[org.http4k.core.BodyMode] with
    extension (m: org.http4k.core.BodyMode)
      def describe: String = m match
        case org.http4k.core.BodyMode.Memory => "memory"
        case org.http4k.core.BodyMode.Stream => "stream"

  given describeEither[L, R]: Describe[Either[L, R]] with
    extension (e: Either[L, R])
      def describe: String = e match
        case Either.Right(v) => "Right(" + v + ")"
        case Either.Left(l) => "Left(" + l + ")"

  given describeOption[A]: Describe[ArrowOption[A]] with
    extension (o: ArrowOption[A])
      def describe: String = o match
        case ArrowSome(v) => "Some(" + v + ")"
        case ArrowNone => "None"

  given describeString: Describe[String] with
    extension (s: String)
      def describe: String = s
