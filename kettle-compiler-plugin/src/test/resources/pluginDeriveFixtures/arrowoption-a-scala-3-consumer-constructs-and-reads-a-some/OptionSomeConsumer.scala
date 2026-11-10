package kettle.consumer.arrow
import arrow.core.Some

object OptionSomeConsumer {
  def run: String = Some[Int](7).value.toString
}
