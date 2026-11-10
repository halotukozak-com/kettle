package kettle.consumer.ctordefaults

object PointFullCopy {
  def run: Int = {
    val p = kettle.sample.Point(1, 2).copy(10, 2)
    p.x + p.y
  }
}
