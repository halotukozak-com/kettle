package kettle.consumer

object RunHandler {
  def run: String = {
    val h = new kettle.sample.Handler[String, Int, kettle.sample.Length](new kettle.sample.Length())
    h.handle("abcd").toString
  }
}
