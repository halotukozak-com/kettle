package kettle.consumer

object Run {
  def run: String = {
    val r = new kettle.sample.Outer.Ranked[String]("b")
    s"${r.value}|${r.held()}"
  }
}
