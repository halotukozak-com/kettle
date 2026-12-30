package kettle.consumer.coroclassliteral

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.coroclassliteral.{describe, kotlinDirect, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def run1[A](future: => Future[A], first: Int): A = {
    val started = future
    release(first)
    await(started)
  }

  def run: String = {
    val viaScala = List(run1(Future.fromSuspend(describe[String]("a")), 10), run1(Future.fromSuspend(describe[java.lang.StringBuilder](Integer.valueOf(7))), 20)).mkString("|")
    { val direct = kotlinDirect(); if (viaScala == direct) s"true|$viaScala" else s"false|$viaScala|$direct" }
  }
}
