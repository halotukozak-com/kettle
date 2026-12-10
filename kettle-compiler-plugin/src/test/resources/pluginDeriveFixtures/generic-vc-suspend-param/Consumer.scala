package kettle.consumer.gvcsuspendparam

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Box, Taker, take, takeTwo}
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    List(
      await(Future.fromSuspend(take(Box("a")))),
      await(Future.fromSuspend(takeTwo(1, Box("b"), "x"))),
      await(Future.fromSuspend(new Taker().take(Box("c"))))
    ).mkString("|")
  }
}
