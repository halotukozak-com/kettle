package kettle.consumer.point

import kettle.sample.Point

object PointUse:
  def run: String =
    val a = Point.apply()
    val b = Point(1, 2)
    s"${a.x}${a.y}|${b.x}${b.y}"
