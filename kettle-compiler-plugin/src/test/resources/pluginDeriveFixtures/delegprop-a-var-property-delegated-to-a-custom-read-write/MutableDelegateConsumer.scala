package kettle.consumer.delegated
import kettle.sample.Slot

object MutableDelegateConsumer {
  def run: String = {
    val s = new Slot()
    val before = s.current
    s.current = "changed"
    before + "->" + s.current
  }
}
