package kettle.consumer.copies

object UseRect:
  def run: String =
    val r = kettle.sample.Shape.Rect(1, 2)
    List(r.copy(h = 9), r.copy(4), r.copy(3, 4)).map(p => p.w.toString + ":" + p.h.toString).mkString(",")
