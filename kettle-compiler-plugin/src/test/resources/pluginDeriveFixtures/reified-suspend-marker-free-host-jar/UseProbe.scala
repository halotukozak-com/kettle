package kettle.consumer.markerfree

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.markerfree.{fail, probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await(future: Future[String]): String = Await.result(future, 10.seconds)

  def run: String = {
    val omitted = Future.fromSuspend(probe[String](1))
    release(5)
    val supplied = Future.fromSuspend(probe[String](2, "own"))
    release(6)
    val failing = Future.fromSuspend(probe[String](3))
    fail("late")
    List(omitted, supplied, failing).map(await).mkString("|")
  }
}
