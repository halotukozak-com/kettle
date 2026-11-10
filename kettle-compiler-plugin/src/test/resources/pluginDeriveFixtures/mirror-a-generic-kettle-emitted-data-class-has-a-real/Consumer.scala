package kettle.consumer.mirror
import kettle.sample.Wrapper
import scala.deriving.Mirror
import scala.compiletime.constValueTuple

object WrapperProductConsumer:
  def run: String =
    val m = summon[Mirror.ProductOf[Wrapper[Int]]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    val elems = Tuple.fromProductTyped(Wrapper(42, "meaning"))(using m).toList.mkString(",")
    labels + "|" + elems
