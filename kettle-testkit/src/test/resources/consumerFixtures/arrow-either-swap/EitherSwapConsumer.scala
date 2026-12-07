package kettle.consumer.arrow
import arrow.core.Either

object EitherSwapConsumer {
  def run(): Unit = {
    val swapped: Either[Int, String] = Either.Right[Int](99).swap()
    val result = swapped match
      case Either.Left(v) => v
      case Either.Right(_) => -1
    println(result)
  }
}
