package kettle.consumer.arrowext
import arrow.core.left

object ArrowExtLeftConsumer {
  def run: String = "boom".left().toString
}
