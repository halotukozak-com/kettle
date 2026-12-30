package kettle.consumer.corocast

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corocast.{castTo, failureName, kotlinDirect, release, safeCastTo}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def run1[A](future: => Future[A], first: Int): A = {
    val started = future
    release(first)
    await(started)
  }

  private def outcome(future: => Future[String], first: Int): String = {
    val started = future
    release(first)
    scala.util.Try(await(started)).fold(_.getClass.getSimpleName, identity)
  }

  def run: String = {
    val viaScala = List(
      outcome(Future.fromSuspend(castTo[String]("a")), 10),
      outcome(Future.fromSuspend(castTo[String](Integer.valueOf(3))), 20),
      outcome(Future.fromSuspend(safeCastTo[String]("b")), 30),
      outcome(Future.fromSuspend(safeCastTo[String](Integer.valueOf(3))), 40)
    ).mkString("|")
    { val direct = kotlinDirect(); if (viaScala == direct) s"true|$viaScala" else s"false|$viaScala|$direct" }
  }
}
