package kettle.consumer.arrow
import arrow.core.Either

object EitherMatchConsumer:
  def describe(e: Either[String, Int]): String = e match
    case Either.Left(v) => "left:" + v
    case Either.Right(v) => "right:" + v

  def run: String =
    val l: Either[String, Int] = Either.Left[String]("boom")
    val r: Either[String, Int] = Either.Right[Int](7)
    describe(l) + "|" + describe(r)
