package kettle.consumer.defaultbeforevararg

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Labels, label, later, total, wrap}
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    List(
      label("a"),
      label("a", "b", "c"),
      total(7).toString,
      total(7, 1).toString,
      total(7, 1, 2).toString,
      total(7)(1).toString,
      "w".wrap(),
      "w".wrap("x"),
      Labels.of("o"),
      Labels.of("o", "p"),
      await(Future.fromSuspend(later("s"))),
      await(Future.fromSuspend(later("s", "t"))),
      await(Future.fromSuspend(later("s", 9, "t")))
    ).mkString("|")
  }
}
