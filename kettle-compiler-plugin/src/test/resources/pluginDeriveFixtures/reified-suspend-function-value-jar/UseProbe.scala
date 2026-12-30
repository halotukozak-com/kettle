package kettle.consumer.funvalue

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.funvalue.{parking, probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val future = Future.fromSuspend(probe[String]("a", 1, parking()))
    val waitingForFirst = !future.isCompleted
    release(10)
    val waitingForSecond = !future.isCompleted
    release(100)
    s"$waitingForFirst,$waitingForSecond|${Await.result(future, 10.seconds)}"
  }
}
