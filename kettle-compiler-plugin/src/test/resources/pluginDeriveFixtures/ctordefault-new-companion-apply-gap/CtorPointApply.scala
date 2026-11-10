package kettle.consumer.ctors

object CtorPointApply:
  def run: Int =
    val p = kettle.sample.Point(1)
    p.x + p.y
