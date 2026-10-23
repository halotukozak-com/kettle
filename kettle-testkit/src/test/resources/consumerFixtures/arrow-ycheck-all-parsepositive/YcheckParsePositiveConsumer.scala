package kettle.consumer.arrow
import com.example.arrowglue.parsePositive
import arrow.core.Either

object YcheckParsePositiveConsumer {
  def describe(e: Either[String, Int]): String = e match {
    case Either.Left(reason) => "Left(" + reason + ")"
    case Either.Right(value) => "Right(" + value + ")"
  }
  def run(): String = describe(parsePositive("42")) + "|" + describe(parsePositive("-7"))
}
