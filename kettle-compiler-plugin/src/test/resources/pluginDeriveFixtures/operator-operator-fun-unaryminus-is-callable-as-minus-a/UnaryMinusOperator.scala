package kettle.consumer.ops
import kettle.sample.Vec

object UnaryMinusOperator {
  def run: String = {
    val v0 = new Vec(3, -4)
    val v = -v0
    v.show()
  }
}
