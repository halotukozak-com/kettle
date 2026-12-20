package kettle.consumer

object Run {
  def run: String = {
    val r = new kettle.sample.Ranked[String]("a")
    r.value = "b"
    r.value
  }
}
