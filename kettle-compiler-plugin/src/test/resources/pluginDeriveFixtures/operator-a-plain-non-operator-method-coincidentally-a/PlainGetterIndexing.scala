package kettle.consumer.ops
import kettle.sample.PlainGetter

object PlainGetterIndexing {
  def run: Int = {
    val g = new PlainGetter(100)
    g(3)
  }
}
