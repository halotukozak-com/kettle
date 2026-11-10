package kettle.consumer

object C {
  def describe(o: kettle.sample.Outcome[String, Int]): Int = o match {
    case f: kettle.sample.Outcome.Failure[String] => 0
    case s: kettle.sample.Outcome.Success[Int] => 1
  }
}
