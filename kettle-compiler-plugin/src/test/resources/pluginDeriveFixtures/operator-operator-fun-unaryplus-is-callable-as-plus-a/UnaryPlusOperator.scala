package kettle.consumer.ops
import kettle.sample.Vec

object UnaryPlusOperator {
  def run: String = (+(new Vec(3, -4))).show()
}
