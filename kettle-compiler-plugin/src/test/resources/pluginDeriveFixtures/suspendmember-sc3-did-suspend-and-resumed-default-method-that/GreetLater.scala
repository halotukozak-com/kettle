package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object GreetLater {
  def run: String = {
    val gate = new Gate()
    val g: Greeting = new DefaultGreeting()
    val f = Future.fromSuspend(g.greetLater(gate, "bob"))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
