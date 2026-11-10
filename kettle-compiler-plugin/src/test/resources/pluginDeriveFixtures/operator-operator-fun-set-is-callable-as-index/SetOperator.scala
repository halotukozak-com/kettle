package kettle.consumer.ops
import kettle.sample.Slots

object SetOperator {
  def run: Int = {
    val m = new Slots()
    m(2) = 7
    m(2)
  }
}
