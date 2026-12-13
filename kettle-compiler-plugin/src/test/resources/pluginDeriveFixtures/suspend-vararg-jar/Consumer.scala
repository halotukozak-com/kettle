package kettle.consumer.suspendvararg

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Adder, Totals, joined, sum}
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    val more = Seq(3, 4)
    List(
      await(Future.fromSuspend(sum(7))),
      await(Future.fromSuspend(sum(7, 1, 2))),
      await(Future.fromSuspend(sum(7, more*))),
      await(Future.fromSuspend("a".joined("b", "c"))),
      await(Future.fromSuspend("a".joined())),
      await(Future.fromSuspend(Totals.count("x", "y"))),
      await(Future.fromSuspend(new Adder().add(1, Array(2, 3))))
    ).mkString("|")
  }
}
