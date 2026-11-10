package kettle.consumer.ctordefaults

object PointPartialCopy {
  def run: Int = {
    val p = kettle.sample.Point(1, 2).copy(x = 10)
    p.x + p.y
  }
}
