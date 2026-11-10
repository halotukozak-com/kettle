package kettle.consumer.arrow
import arrow.core.Ior

object IorBothConsumer {
  def run: String = {
    val b = Ior.Both[String, Int]("boom", 7)
    b.leftValue + "/" + b.rightValue.toString
  }
}
