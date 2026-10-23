package kettle.consumer
import kettle.extctx.Point
import kettle.extctx.+
object PlusSymbolicConsumer {
  def run(): Int = (Point(1, 1) + Point(2, 2)).x
}
