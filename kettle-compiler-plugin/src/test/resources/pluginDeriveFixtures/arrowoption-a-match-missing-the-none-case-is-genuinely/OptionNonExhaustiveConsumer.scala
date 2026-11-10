package kettle.consumer.arrow
import arrow.core.{Option, Some}

object OptionNonExhaustiveConsumer {
  def describe(o: Option[Int]): String = o match {
    case Some(v) => "some:" + v
  }
}
