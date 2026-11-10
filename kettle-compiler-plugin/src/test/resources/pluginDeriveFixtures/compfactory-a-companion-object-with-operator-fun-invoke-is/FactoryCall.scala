package kettle.consumer.factory
import kettle.sample.Point

object FactoryCall:
  def run: String =
    val p = Point(3, 4)
    p.x.toString + "," + p.y.toString
