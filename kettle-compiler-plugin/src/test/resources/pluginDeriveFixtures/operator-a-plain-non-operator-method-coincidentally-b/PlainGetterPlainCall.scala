package kettle.consumer.ops
import kettle.sample.PlainGetter

object PlainGetterPlainCall {
  def run: Int = {
    val g = new PlainGetter(100)
    g.get(3)
  }
}
