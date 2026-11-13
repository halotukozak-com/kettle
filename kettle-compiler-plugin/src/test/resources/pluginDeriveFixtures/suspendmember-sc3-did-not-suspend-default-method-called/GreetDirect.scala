package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object GreetDirect {
  def run: String = {
    val f = Future.fromSuspend(new DefaultGreeting().greet("bob"))
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
