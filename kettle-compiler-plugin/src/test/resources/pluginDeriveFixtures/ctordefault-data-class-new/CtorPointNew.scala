package kettle.consumer.ctors

object CtorPointNew:
  def run: Int =
    val p = new kettle.sample.Point(1)
    p.x + p.y
