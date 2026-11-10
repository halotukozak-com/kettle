package kettle.consumer.delegated
import kettle.sample.LazyHolder

object LazyConsumer {
  def run: String = {
    val h = new LazyHolder()
    h.value
  }
}
