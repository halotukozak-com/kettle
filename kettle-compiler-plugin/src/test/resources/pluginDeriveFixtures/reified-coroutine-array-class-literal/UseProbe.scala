package kettle.consumer.coroarrayclassliteral

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.coroarrayclassliteral.{describeArray, kotlinDirect, release}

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
    val viaScala = List(run1(Future.fromSuspend(describeArray[String]()), 10), run1(Future.fromSuspend(describeArray[Int]()), 20)).mkString("|")
    { val direct = kotlinDirect(); if (viaScala == direct) s"true|$viaScala" else s"false|$viaScala|$direct" }
  }
}
