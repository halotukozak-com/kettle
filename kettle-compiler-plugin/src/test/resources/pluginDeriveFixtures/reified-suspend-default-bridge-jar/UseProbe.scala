package kettle.consumer.defaulted

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.defaulted.{fail, probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await(future: Future[String]): String = Await.result(future, 10.seconds)

  def run: String = {
    val omitted = Future.fromSuspend(probe[String]("a", 1))
    release(10)
    release(100)
    val supplied = Future.fromSuspend(probe[String](Integer.valueOf(2), 2, 7, "q"))
    release(20)
    release(200)
    val failingFirst = Future.fromSuspend(probe[String]("a", 3))
    fail("early")
    val failingSecond = Future.fromSuspend(probe[String]("a", 4, 5, "r"))
    release(1)
    fail("late")
    List(omitted, supplied, failingFirst, failingSecond).map(await).mkString("|")
  }
}
