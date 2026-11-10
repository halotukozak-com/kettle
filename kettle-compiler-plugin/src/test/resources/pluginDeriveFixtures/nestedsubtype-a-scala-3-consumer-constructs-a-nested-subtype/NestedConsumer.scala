package kettle.consumer.nested
import kettle.sample.Outcome

object NestedConsumer {
  def run: String = Outcome.Success[Int](7).value.toString
}
