package kettle.consumer.arrow
import arrow.core.{Option, Some}

object OptionWrongTypeConsumer {
  val x: Option[String] = Some[Int](7)
}
