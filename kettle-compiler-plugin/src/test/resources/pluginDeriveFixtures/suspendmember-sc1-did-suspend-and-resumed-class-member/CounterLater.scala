package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object CounterLater {
  def run: String = {
    val gate = new Gate()
    val f = Future.fromSuspend(new Counter(40).answerLater(gate))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
