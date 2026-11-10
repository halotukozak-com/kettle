package kettle.consumer.defaults
import kettle.sample.Box

object InstanceOneDefault {
  def run: Int = {
    val b = new Box(2, 3)
    b.resize(7)
  }
}
