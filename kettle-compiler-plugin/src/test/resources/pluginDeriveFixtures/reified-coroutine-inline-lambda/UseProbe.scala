package kettle.consumer.coroinlinelambda

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.coroinlinelambda.{inLambda, kotlinDirect, release}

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
    val viaScala = run1(Future.fromSuspend(inLambda[String]("a", Integer.valueOf(2))), 10)
    val direct = kotlinDirect()
    if (viaScala == direct) s"true|$viaScala" else s"false|$viaScala|$direct"
  }
}
