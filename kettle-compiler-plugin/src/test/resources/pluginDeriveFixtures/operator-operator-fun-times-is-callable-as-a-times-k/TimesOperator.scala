package kettle.consumer.ops
import kettle.sample.Vec

object TimesOperator {
  def run: String = (new Vec(2, 3) * 4).show()
}
