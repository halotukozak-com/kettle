package kettle.consumer.corocastbound

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corocastbound.{bounded, kotlinDirect, release}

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
    val started = Future.fromSuspend(bounded[Integer]("a"))
    release(5)
    release(6)
    val viaScala = await(started)
    val direct = kotlinDirect()
    if (viaScala == direct) s"true|$viaScala" else s"false|$viaScala|$direct"
  }
}
