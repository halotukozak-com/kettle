package kettle.consumer
import kettle.extctx.Point
import kettle.extctx.plus
object PlusDotConsumer {
  def run(): Int = Point(1, 1).plus(Point(2, 2)).x
}
