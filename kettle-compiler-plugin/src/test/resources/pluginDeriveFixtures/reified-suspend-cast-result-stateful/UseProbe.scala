package kettle.consumer.castresult

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.castresult.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt
import scala.util.Try

object UseProbe {
  private def await(future: Future[String]): String =
    Try(Await.result(future, 10.seconds)).fold(e => "ex:" + e.getClass.getSimpleName, identity)

  def run: String = {
    val matching = Future.fromSuspend(probe[String]("ok"))
    release("x")
    release("y")
    val wrong = Future.fromSuspend(probe[String]("bad"))
    release("x")
    release(Integer.valueOf(7))
    s"${await(matching)}|${await(wrong)}"
  }
}
