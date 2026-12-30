package kettle.consumer.reflocal

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.reflocal.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val future = Future.fromSuspend(probe[String]("a", 3))
    release(4)
    val waitingForSecond = !future.isCompleted
    release(5)
    s"$waitingForSecond|${Await.result(future, 10.seconds)}"
  }
}
