package kettle.consumer.hosted

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.hosted.{Registry, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val registry = new Registry("reg")
    val future = Future.fromSuspend(registry.probe[String]("a", 1))
    val waitingForFirst = !future.isCompleted
    release(10)
    val waitingForSecond = !future.isCompleted
    release(100)
    s"$waitingForFirst,$waitingForSecond|${Await.result(future, 10.seconds)}"
  }
}
