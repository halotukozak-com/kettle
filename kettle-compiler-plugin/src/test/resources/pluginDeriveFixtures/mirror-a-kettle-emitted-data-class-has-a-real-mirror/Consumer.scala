package kettle.consumer.mirror
import kettle.sample.Point
import scala.deriving.Mirror
import scala.compiletime.constValueTuple

object PointProductConsumer:
  def run: String =
    val m = summon[Mirror.ProductOf[Point]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    val elems = Tuple.fromProductTyped(Point(3, 4))(using m).toList.mkString(",")
    labels + "|" + elems
