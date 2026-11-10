package kettle.consumer.arrow
import arrow.core.Either

object EitherRightConsumer:
  def run: String = Either.Right[Int](7).value.toString
