package kettle.consumer.nullhandler

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.nullhandler.{handlerLocal, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val future = Future.fromSuspend(handlerLocal[String]("a"))
    val pending = !future.isCompleted
    release(1)
    release(2)
    s"$pending|${Await.result(future, 10.seconds)}"
  }
}
