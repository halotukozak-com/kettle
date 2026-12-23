package kettle.consumer.resultgeneric

import kettle.sample.*
import kotlin.Result

object Consumer {
  def run: String = {
    val p: Producer[Result[Int]] = FailingProducer()
    List(
      p.produce().toString.startsWith("Failure"),
      failures().get(0).toString.startsWith("Failure"),
      failures().get(1).toString,
      supplier().invoke().toString.startsWith("Failure"),
      pair().getFirst.toString.startsWith("Failure"),
      holder().value.toString.startsWith("Failure"),
      handle(r => r.toString.take(7)),
      recovered(),
      attempt[Int](() => throw new IllegalStateException("t")).toString.startsWith("Failure"),
      describe(failing())(),
      nested().toString.startsWith("Success(Failure"),
      mapped().toString.startsWith("Failure"),
      folded(),
      onFail()
    ).mkString("|")
  }
}
