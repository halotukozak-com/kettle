package kettle.consumer.loopy

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.loopy.{probe, release, until}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val summed = Future.fromSuspend(probe[String]("a", 3))
    val first = !summed.isCompleted
    release(10)
    release(20)
    val third = !summed.isCompleted
    release(30)
    val skipped = Await.result(Future.fromSuspend(probe[String]("a", 0)), 10.seconds)
    val bounded = Future.fromSuspend(until[String]("a", 5))
    release(2)
    release(2)
    release(3)
    s"$first,$third|${Await.result(summed, 10.seconds)}|$skipped|${Await.result(bounded, 10.seconds)}"
  }
}
