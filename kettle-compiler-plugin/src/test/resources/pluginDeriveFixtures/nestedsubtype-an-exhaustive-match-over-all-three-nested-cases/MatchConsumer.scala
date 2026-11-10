package kettle.consumer.nested
import kettle.sample.Outcome

object MatchConsumer {
  def describe(o: Outcome[String, Int]): String = o match {
    case Outcome.Failure(e) => "failure:" + e
    case Outcome.Success(v) => "success:" + v
    case Outcome.Partial(e, v) => "partial:" + e + "/" + v
  }

  def run: String = {
    val f: Outcome[String, Int] = Outcome.Failure[String]("boom")
    val s: Outcome[String, Int] = Outcome.Success[Int](7)
    val p: Outcome[String, Int] = Outcome.Partial[String, Int]("boom", 7)
    List(describe(f), describe(s), describe(p)).mkString("|")
  }
}
