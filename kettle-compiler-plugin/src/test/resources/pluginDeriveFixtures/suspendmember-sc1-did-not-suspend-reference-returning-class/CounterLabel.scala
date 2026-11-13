package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object CounterLabel {
  def run: String = {
    val f = Future.fromSuspend(new Counter(40).label("n="))
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
