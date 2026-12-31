package kettle.consumer.corocallshost

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corocallshost.{callsInner, kotlinDirect, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def run1[A](future: => Future[A], first: Int): A = {
    val started = future
    release(first)
    await(started)
  }

  private def run2(future: => Future[String], first: Int, second: Int): String = {
    val started = future
    release(first)
    release(second)
    await(started)
  }

  def run: String = {
    val viaScala = List(
      run2(Future.fromSuspend(callsInner[String]("a")), 10, 20),
      run2(Future.fromSuspend(callsInner[String](Integer.valueOf(3))), 30, 40)
    ).mkString("|")
    val direct = kotlinDirect()
    if (viaScala == direct) s"true|$viaScala" else s"false|$viaScala|$direct"
  }
}
