package kettle.consumer.computed

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.computed.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val future = Future.fromSuspend(probe[String]("a", 1))
    val waitingForFirst = !future.isCompleted
    release(10)
    val waitingForSecond = !future.isCompleted
    release(100)
    s"$waitingForFirst,$waitingForSecond|${Await.result(future, 10.seconds)}"
  }
}
