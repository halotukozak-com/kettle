package kettle.consumer

object RunLabeled {
  def run: Int = new kettle.sample.Labeled[String]("b").rank("a")
}
