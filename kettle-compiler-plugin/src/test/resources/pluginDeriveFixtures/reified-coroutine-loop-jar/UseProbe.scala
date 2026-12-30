package kettle.consumer.coroloop

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.coroloop.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val future = Future.fromSuspend(probe[String]("a", 3))
    release(10)
    release(20)
    val beforeLast = !future.isCompleted
    release(30)
    val empty = await(Future.fromSuspend(probe[String]("a", 0)))
    s"$beforeLast|${await(future)}|$empty"
  }
}
