package kettle.consumer.arrow
import arrow.core.Either

object EitherLeftConsumer:
  def run: String = Either.Left[String]("boom").value
