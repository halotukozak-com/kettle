package kettle.consumer.mirror
import kettle.sample.{NestedChild, LeafA, LeafB}
import scala.deriving.Mirror
import scala.compiletime.constValueTuple

object NestedChildSumConsumer:
  def run: String =
    val m = summon[Mirror.SumOf[NestedChild]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    val ordinals = List[NestedChild](LeafA(1), LeafB(2)).map(m.ordinal).mkString(",")
    labels + "|" + ordinals
