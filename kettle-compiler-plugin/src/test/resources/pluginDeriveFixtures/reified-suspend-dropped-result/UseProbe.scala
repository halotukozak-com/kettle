package kettle.consumer.dropped

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.dropped.{probe, recording, relay, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val direct = Future.fromSuspend(probe[String]("a", 1))
    val waitingDirect = !direct.isCompleted
    release(10)
    val viaValue = Future.fromSuspend(relay[String]("a", 2, recording()))
    val waitingValue = !viaValue.isCompleted
    release(20)
    s"$waitingDirect,$waitingValue|${Await.result(direct, 10.seconds)}|${Await.result(viaValue, 10.seconds)}"
  }
}
