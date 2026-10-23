package kettle.consumer.arrow
import arrow.core.Either
import arrow.core.right
import arrow.core.left

object ArrowExtConsumer {
  def run(): String = 7.right().toString + "|" + "boom".left().toString
}
