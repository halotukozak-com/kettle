package kettle.consumer.arrow
import arrow.core.Either

object EitherVarianceConsumer {
  def run(): Int = {
    val n: Either[Nothing, Int] = Either.Right[Int](1)
    val w: Either[String, Int] = n
    w match {
      case Either.Left(_) => -1
      case Either.Right(v) => v
    }
  }
}
