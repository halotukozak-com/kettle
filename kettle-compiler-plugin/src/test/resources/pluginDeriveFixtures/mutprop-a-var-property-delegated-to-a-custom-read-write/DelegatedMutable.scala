package kettle.consumer.mutable
import kettle.sample.LazyBackedCounter

object DelegatedMutable {
  def run: String = {
    val c = new LazyBackedCounter()
    val before = c.tracked
    c.tracked = 99
    val after = c.tracked
    before.toString + "->" + after.toString
  }
}
