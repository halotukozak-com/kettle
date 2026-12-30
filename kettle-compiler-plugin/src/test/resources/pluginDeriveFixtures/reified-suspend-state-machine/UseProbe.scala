package kettle.consumer.stateful

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.stateful.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def settle(future: Future[String], value: Int): (Boolean, String) = {
    val waited = !future.isCompleted
    release(value)
    waited -> Await.result(future, 10.seconds)
  }

  def run: String = {
    val (firstWaited, first) = settle(Future.fromSuspend(probe[String]("a", 2)), 40)
    val (secondWaited, second) = settle(Future.fromSuspend(probe[String](Integer.valueOf(1), 0)), 7)
    s"$firstWaited,$secondWaited|$first|$second"
  }
}
