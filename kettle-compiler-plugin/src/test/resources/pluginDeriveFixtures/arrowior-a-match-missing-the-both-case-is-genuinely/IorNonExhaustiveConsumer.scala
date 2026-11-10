package kettle.consumer.arrow
import arrow.core.Ior

object IorNonExhaustiveConsumer {
  def describe(i: Ior[String, Int]): String = i match {
    case Ior.Left(v) => "left:" + v
    case Ior.Right(v) => "right:" + v
  }
}
