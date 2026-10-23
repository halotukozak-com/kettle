package kettle.consumer.arrow
import arrow.core.Either

object EitherSwapConsumer {
  def run(): Int = {
    val swapped: Either[Int, String] = Either.Right[Int](99).swap()
    swapped match {
      case Either.Left(v) => v
      case Either.Right(_) => -1
    }
  }
}
