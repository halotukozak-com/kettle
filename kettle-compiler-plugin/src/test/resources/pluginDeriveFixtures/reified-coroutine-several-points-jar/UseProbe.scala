package kettle.consumer.coroseveral

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.coroseveral.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val future = Future.fromSuspend(probe[String]("a"))
    val afterStart = !future.isCompleted
    release(10)
    val afterFirst = !future.isCompleted
    release(20)
    val afterSecond = !future.isCompleted
    release(30)
    s"$afterStart,$afterFirst,$afterSecond|${await(future)}"
  }
}
