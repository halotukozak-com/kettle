package kettle.consumer.mirror
import kettle.sample.Point
import scala.annotation.nowarn
import scala.deriving.Mirror
import scala.compiletime.{constValue, constValueTuple, erasedValue, summonInline}

trait Show[T]:
  def show(t: T): String

object Show:
  given Show[Int] = (t: Int) => t.toString
  given Show[String] = (t: String) => t
  given Show[Double] = (t: Double) => t.toString

  inline def summonAll[T <: Tuple]: List[Show[?]] =
    inline erasedValue[T] match
      case _: EmptyTuple => Nil
      case _: (t *: ts)  => summonInline[Show[t]] :: summonAll[ts]

  // @nowarn: the anonymous Show[T] instance below is intentionally duplicated at each inline
  // call site (scalac's own [E197] observation) -- harmless for this test's purposes, and
  // orthogonal to what this test checks, so it is suppressed rather than worked around.
  @nowarn("msg=duplicated at each inline site")
  inline def derived[T](using m: Mirror.ProductOf[T]): Show[T] =
    val label = constValue[m.MirroredLabel]
    val names = constValueTuple[m.MirroredElemLabels].productIterator.map(_.toString).toList
    val shows = summonAll[m.MirroredElemTypes]
    new Show[T]:
      def show(t: T): String =
        names
          .zip(t.asInstanceOf[Product].productIterator.toList)
          .zip(shows)
          .map { case ((n, v), s) => n + "=" + s.asInstanceOf[Show[Any]].show(v) }
          .mkString(label + "(", ",", ")")

case class NativePoint(x: Int, y: Int) derives Show

object DerivesConsumer:
  // The only achievable equivalent of a `derives` clause for a type declared in Kotlin, not Scala.
  given Show[Point] = Show.derived

  def run: String =
    summon[Show[Point]].show(Point(3, 4)) + "|" + summon[Show[NativePoint]].show(NativePoint(1, 2))
