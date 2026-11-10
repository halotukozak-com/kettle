package kettle.consumer.arrow
import arrow.core.Either

object EitherVarianceNarrow:
  val w: Either[String, Int] = Either.Right[Int](7)
  val bad: Either[Nothing, Int] = w
