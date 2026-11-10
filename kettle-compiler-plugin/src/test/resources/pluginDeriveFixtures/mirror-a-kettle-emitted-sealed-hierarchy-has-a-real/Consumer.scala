package kettle.consumer.mirror
import kettle.sample.{Shape, Circle, Square}
import scala.deriving.Mirror
import scala.compiletime.constValueTuple

object ShapeSumConsumer:
  def run: String =
    val m = summon[Mirror.SumOf[Shape]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    val ordinals = List[Shape](Circle(1.5), Square(2.0)).map(m.ordinal).mkString(",")
    labels + "|" + ordinals
