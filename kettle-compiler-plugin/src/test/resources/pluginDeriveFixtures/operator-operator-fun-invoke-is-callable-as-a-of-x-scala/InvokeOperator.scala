package kettle.consumer.ops
import kettle.sample.Adder

object InvokeOperator {
  def run: Int = {
    val add10 = new Adder(10)
    add10(5)
  }
}
