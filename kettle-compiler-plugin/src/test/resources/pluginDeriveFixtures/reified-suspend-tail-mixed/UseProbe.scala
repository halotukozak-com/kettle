package kettle.consumer.tailmixed

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.tailmixed.{drain, drainedValue, probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  def run: String = {
    val value = Future.fromSuspend(probe[String]("a", 1))
    val first = !value.isCompleted
    release(10)
    val second = !value.isCompleted
    release(100)
    val mismatch = Future.fromSuspend(probe[Int]("a", 1))
    release(3)
    val other = Await.result(mismatch, 10.seconds)
    val unit = Future.fromSuspend(drain[String]("a", 2))
    release(5)
    release(7)
    Await.result(unit, 10.seconds)
    s"$first,$second|${Await.result(value, 10.seconds)}|$other|${drainedValue()}"
  }
}
