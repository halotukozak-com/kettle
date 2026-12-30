package kettle.consumer.corowide

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corowide.{probe, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val future = Future.fromSuspend(probe[String]("a", 100L, 2.0))
    release(10)
    await(future)
  }
}
