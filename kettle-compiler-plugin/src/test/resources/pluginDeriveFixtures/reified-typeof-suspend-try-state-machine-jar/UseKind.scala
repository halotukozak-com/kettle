package kettle.consumer.typeofguarded

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.typeofguarded.{fail, release, typeName}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseKind {
  private def await(future: Future[String]): String = Await.result(future, 10.seconds)

  def run: String = {
    val succeeding = Future.fromSuspend(typeName[String]("a:"))
    release(7)
    val failing = Future.fromSuspend(typeName[Integer]("b:"))
    fail("boom")
    s"${await(succeeding)}|${await(failing)}"
  }
}
