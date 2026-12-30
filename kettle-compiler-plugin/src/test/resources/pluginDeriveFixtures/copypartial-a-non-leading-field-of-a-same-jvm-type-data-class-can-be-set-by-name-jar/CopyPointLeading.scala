package kettle.consumer.copies

object CopyPointLeading:
  def run: String =
    val base = kettle.sample.Point(1, 2)
    val byName = base.copy(y = 20)
    val positional = base.copy(5)
    val both = base.copy(y = 7, x = 6)
    val full = base.copy(3, 4)
    val none = base.copy()
    List(byName, positional, both, full, none).map(p => p.x.toString + ":" + p.y.toString).mkString(",")
