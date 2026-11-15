package kettle.consumer.ctors

object CtorPointApply:
  def run: Int =
    val reduced = kettle.sample.Point(1)
    val full = kettle.sample.Point(1, 7)
    val viaNew = new kettle.sample.Point(1)
    reduced.y * 100 + full.y * 10 + viaNew.y
