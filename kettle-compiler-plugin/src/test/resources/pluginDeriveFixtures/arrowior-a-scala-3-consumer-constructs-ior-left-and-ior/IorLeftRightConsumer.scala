package kettle.consumer.arrow
import arrow.core.Ior

object IorLeftRightConsumer {
  def run: String = {
    val l = Ior.Left[String]("boom")
    val r = Ior.Right[Int](7)
    l.value + "/" + r.value.toString
  }
}
