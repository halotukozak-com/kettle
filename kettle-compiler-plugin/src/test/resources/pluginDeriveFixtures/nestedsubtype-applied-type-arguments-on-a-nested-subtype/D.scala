package kettle.consumer.bad
import kettle.sample.Outcome

object D {
  val x: Outcome[String, String] = Outcome.Success[Int](7)
}
