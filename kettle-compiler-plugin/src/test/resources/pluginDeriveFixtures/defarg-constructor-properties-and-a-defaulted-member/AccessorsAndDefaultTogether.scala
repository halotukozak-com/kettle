package kettle.consumer.defaults
import kettle.sample.Box

object AccessorsAndDefaultTogether {
  def run: String = {
    val b = new Box(2, 3)
    val resized = b.resize(7)
    b.width.toString + "," + b.height.toString + "," + resized.toString
  }
}
