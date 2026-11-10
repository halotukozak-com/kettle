package kettle.consumer.mutable
import kettle.sample.Counter

object IntCounter {
  def run: String = {
    val c = new Counter()
    val before = c.value
    c.value = 42
    val after = c.value
    before.toString + "->" + after.toString
  }
}
