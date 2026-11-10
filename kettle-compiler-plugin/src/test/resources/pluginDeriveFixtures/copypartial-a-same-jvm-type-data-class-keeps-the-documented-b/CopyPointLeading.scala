package kettle.consumer.copies

object CopyPointLeading:
  def run: String =
    val p = kettle.sample.Point(1, 2).copy(y = 20)
    p.x.toString + ":" + p.y.toString
