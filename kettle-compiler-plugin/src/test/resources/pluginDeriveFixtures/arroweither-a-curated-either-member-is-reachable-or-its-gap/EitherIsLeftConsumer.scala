package kettle.consumer.arrow
import arrow.core.Either

object EitherIsLeftConsumer {
  def run: String = {
    val l: Either[String, Int] = Either.Left[String]("boom")
    val r: Either[String, Int] = Either.Right[Int](7)
    l.isLeft().toString + "/" + r.isLeft().toString
  }
}
