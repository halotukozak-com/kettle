package kettle.consumer
import kettle.dataenum.Money
object MirrorProductCurrencyConsumer {
  def run(): String =
    summon[scala.deriving.Mirror.ProductOf[Money]].fromProduct((11, "USD")).asInstanceOf[Money].currency
}
