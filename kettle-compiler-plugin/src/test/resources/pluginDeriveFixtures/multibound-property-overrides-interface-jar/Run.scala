package kettle.consumer

object Run {
  def run: String = new kettle.sample.Ranked[String]("v").value
}
