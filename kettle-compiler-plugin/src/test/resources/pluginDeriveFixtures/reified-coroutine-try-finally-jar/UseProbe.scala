package kettle.consumer.corotry

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corotry.{fail, probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val succeeding = Future.fromSuspend(probe[String]("a", 1))
    release(5)
    val failing = Future.fromSuspend(probe[String](Integer.valueOf(2), 2))
    fail("boom")
    s"${await(succeeding)}|${await(failing)}"
  }
}
