package kettle.consumer

object Run {
  def run: String = {
    val r = new kettle.sample.Ranked[String](Array("a", "b"))
    r.first()
  }
}
