package kettle.consumer
import kettle.dataenum.Money
object MirrorProductAmountConsumer {
  def run(): Int =
    summon[scala.deriving.Mirror.ProductOf[Money]].fromProduct((11, "USD")).asInstanceOf[Money].amount
}
