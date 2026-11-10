package kettle.consumer.arrow
import arrow.core.Ior

object IorVarianceWiden {
  def run: String = {
    val n: Ior[Nothing, Int] = Ior.Right[Int](7)
    val w: Ior[String, Int] = n
    w.toString
  }
}
