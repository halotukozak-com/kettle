package kettle.consumer.arrow
import arrow.core.Ior

object IorVarianceNarrow {
  val w: Ior[String, Int] = Ior.Right[Int](7)
  val bad: Ior[Nothing, Int] = w
}
