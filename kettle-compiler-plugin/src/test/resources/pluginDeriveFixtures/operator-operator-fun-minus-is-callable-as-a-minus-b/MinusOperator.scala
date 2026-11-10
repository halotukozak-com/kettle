package kettle.consumer.ops
import kettle.sample.Vec

object MinusOperator {
  def run: String = (new Vec(10, 20) - new Vec(1, 2)).show()
}
