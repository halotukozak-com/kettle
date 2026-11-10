package kettle.consumer.ops
import kettle.sample.Vec

object PlusOperator {
  def run: String = {
    val v = new Vec(1, 2) + new Vec(10, 20)
    v.show()
  }
}
