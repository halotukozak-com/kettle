package kettle.consumer
import kettle.dataenum.Money
object MirrorProductConsumer {
  def run(): Int =
    summon[scala.deriving.Mirror.ProductOf[Money]].fromProduct((7, "GBP")).asInstanceOf[Money].amount
}
