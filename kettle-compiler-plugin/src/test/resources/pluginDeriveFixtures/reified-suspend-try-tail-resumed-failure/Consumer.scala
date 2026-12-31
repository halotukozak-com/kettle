package kettle.consumer.trytail

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.trytail.{fail, guarded, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  def run: String = {
    val good = Future.fromSuspend(guarded[String]("s"))
    release(4)
    val bad = Future.fromSuspend(guarded[String](Int.box(1)))
    fail("late")
    List(good, bad).map(Await.result(_, 10.seconds)).mkString("|")
  }
}
