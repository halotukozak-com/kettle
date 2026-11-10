package kettle.consumer.arrow
import arrow.core.Either

object EitherNonExhaustiveConsumer {
  def describe(e: Either[String, Int]): String = e match {
    case Either.Right(v) => "right:" + v
  }
}
