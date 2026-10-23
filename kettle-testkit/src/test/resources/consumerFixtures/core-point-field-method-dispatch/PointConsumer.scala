package kettle.consumer
import kettle.core.Point
object PointConsumer {
  def run(): Int = {
    val p = new Point(1, 2)
    p.x + p.sum()
  }
}
