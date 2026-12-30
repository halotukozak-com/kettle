package kettle.consumer.typeofarg

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.typeofarg.{fail, guarded, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await(future: Future[String]): String = Await.result(future, 10.seconds)

  def run: String = {
    val succeeding = Future.fromSuspend(guarded[String]("a"))
    release(5)
    val failing = Future.fromSuspend(guarded[String]("b"))
    fail("boom")
    s"${await(succeeding)}|${await(failing)}"
  }
}
