package kettle.consumer.delegated
import kettle.sample.Box

object CustomDelegateConsumer {
  def run: Int = {
    val b = new Box(42)
    b.tracked
  }
}
