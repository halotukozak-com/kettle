package kettle.consumer
import kettle.extctx.Point
import kettle.extctx.doubled
object DoubledConsumer {
  def run(): Int = Point(3, 4).doubled().x
}
