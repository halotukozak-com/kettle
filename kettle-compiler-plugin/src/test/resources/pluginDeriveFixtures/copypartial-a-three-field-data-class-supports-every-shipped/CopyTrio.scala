package kettle.consumer.copies

object CopyTrio:
  private def show(t: kettle.sample.Trio): String = t.a + "/" + t.b + "/" + t.c.toString
  def run: String =
    val t = kettle.sample.Trio("a", 1, true)
    show(t.copy(a = "z")) + "," +
      show(t.copy(b = 5, c = false)) + "," +
      show(t.copy(a = "x", c = false))
