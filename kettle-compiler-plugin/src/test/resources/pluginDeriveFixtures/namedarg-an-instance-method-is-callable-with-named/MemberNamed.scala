package kettle.consumer.named
import kettle.sample.Box

object MemberNamed {
  def run: Int = {
    val b = new Box(2, 3)
    val resized = b.resize(newHeight = 10, newWidth = 5)
    resized.area()
  }
}
