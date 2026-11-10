package kettle.consumer.mutable
import kettle.sample.Named

object NamedConsumer {
  def run: String = {
    val n = new Named()
    n.label = "first"
    n.label = "second"
    n.label
  }
}
