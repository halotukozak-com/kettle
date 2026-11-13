package kettle.consumer.suspend

import kettle.sample.both
import kettle.sample.fetch
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object MultiDefault {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String = List(
    get(Future.fromSuspend(fetch("u"))),
    get(Future.fromSuspend(fetch("u", 5))),
    get(Future.fromSuspend(fetch("u", 5, 9L))),
    get(Future.fromSuspend(both(1, 2))),
    get(Future.fromSuspend(both(1, 2, "-"))),
    get(Future.fromSuspend(both(1, 2, "-", true)))
  ).mkString(" ")
}
