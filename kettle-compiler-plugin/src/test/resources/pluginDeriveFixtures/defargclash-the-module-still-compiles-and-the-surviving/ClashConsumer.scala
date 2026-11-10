package kettle.consumer.collision
import kettle.sample.clash

object ClashConsumer {
  def run: Int = clash(1, 2, 3, 4) + clash(1, 2, 3)
}
