package kettle.consumer.arrow

import arrow.core.Either
import arrow.core.raise.{either, Raise}

object EitherBindConsumer {
  def parse(text: String): Either[String, Int] =
    text.toIntOption match {
      case Some(n) => Either.Right[Int](n)
      case None    => Either.Left[String](s"not a number: $text")
    }

  def run(): String = {
    val sum: Either[String, Int] = either[String, Int]((raise: Raise[String]) => {
      import raise.*
      parse("20").bind() + parse("22").bind()
    })
    val failed: Either[String, Int] = either[String, Int]((raise: Raise[String]) => {
      import raise.*
      parse("20").bind() + parse("x").bind()
    })
    s"$sum $failed"
  }
}
