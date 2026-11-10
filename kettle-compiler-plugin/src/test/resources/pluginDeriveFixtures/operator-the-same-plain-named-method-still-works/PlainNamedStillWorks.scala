package kettle.consumer.ops
import kettle.sample.Vec

object PlainNamedStillWorks {
  def run: String = {
    val v = new Vec(1, 2).plus(new Vec(10, 20))
    v.show()
  }
}
