package kettle.consumer.mirror
import kettle.sample.{Shape, Circle, Square}
import scala.annotation.nowarn
import scala.deriving.Mirror
import scala.compiletime.{constValue, constValueTuple}

trait ShowSum[T]:
  def show(t: T): String

object ShowSum:
  // @nowarn: see Show.derived's own note on scalac's [E197] "duplicated at each inline site"
  // observation -- harmless here, orthogonal to what this test checks.
  @nowarn("msg=duplicated at each inline site")
  inline def derived[T](using m: Mirror.SumOf[T]): ShowSum[T] =
    val label = constValue[m.MirroredLabel]
    val names = constValueTuple[m.MirroredElemLabels].productIterator.map(_.toString).toList
    new ShowSum[T]:
      def show(t: T): String = label + "." + names(m.ordinal(t))

object DerivesSumConsumer:
  given ShowSum[Shape] = ShowSum.derived

  def run: String =
    summon[ShowSum[Shape]].show(Square(2.0)) + "|" + summon[ShowSum[Shape]].show(Circle(1.5))
