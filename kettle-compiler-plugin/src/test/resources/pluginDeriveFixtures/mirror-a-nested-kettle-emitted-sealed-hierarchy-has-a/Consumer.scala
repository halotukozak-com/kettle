package kettle.consumer.mirror
import kettle.sample.{Nested, NestedChild, LeafA, OtherChild}
import scala.deriving.Mirror
import scala.compiletime.constValueTuple

object NestedRootSumConsumer:
  def run: String =
    val m = summon[Mirror.SumOf[Nested]]
    val labels = constValueTuple[m.MirroredElemLabels].toList.mkString(",")
    val ordinals = List[Nested](LeafA(1), OtherChild(9)).map(m.ordinal).mkString(",")
    labels + "|" + ordinals
