package kettle.consumer.factory
import kettle.sample2.Point3

object PlainFactory:
  def run: String =
    val p = Point3.create(5, 6)
    p.x.toString + "," + p.y.toString
