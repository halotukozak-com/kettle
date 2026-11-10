package kettle.consumer.arrow
import arrow.core.Either

object EitherVarianceWiden:
  def run: String =
    val n: Either[Nothing, Int] = Either.Right[Int](7)
    val w: Either[String, Int] = n
    w.toString
