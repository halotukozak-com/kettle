package kettle.consumer.copies

object CopyPointTrailing:
  def run: String =
    val p = kettle.sample.Point(1, 2).copy(x = 10)
    p.x.toString + ":" + p.y.toString
