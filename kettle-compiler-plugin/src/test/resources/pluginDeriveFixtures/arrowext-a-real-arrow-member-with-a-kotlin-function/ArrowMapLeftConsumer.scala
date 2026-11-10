package kettle.consumer.arrowext
import arrow.core.Either

object ArrowMapLeftConsumer {
  def run: String = {
    val left: Either[String, Int] = Either.Left("boom")
    left.mapLeft(s => s.length).toString
  }
}
