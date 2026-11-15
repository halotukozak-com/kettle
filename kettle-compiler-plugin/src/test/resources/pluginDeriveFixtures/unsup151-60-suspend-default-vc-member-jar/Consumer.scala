package kettle.consumer.vcsuspenddefault

import kettle.sample.Distance
import kettle.sample.Gate
import kettle.sample.Tag
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object Consumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def later(by: Option[Int]): String = {
    val gate = new Gate()
    val d = Distance(7)
    val f = by match {
      case Some(n) => Future.fromSuspend(d.later(gate, 2, n))
      case None    => Future.fromSuspend(d.later(gate, 2))
    }
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${get(f)}"
  }

  def run: String = {
    val d = Distance(7)
    val t = Tag("x")
    List(
      get(Future.fromSuspend(d.trailing(1))),
      get(Future.fromSuspend(d.trailing(1, 9))),
      get(Future.fromSuspend(d.leading(4))),
      get(Future.fromSuspend(d.leading(3, 4))),
      get(Future.fromSuspend(d.mixed(2))),
      get(Future.fromSuspend(d.mixed(2, 4))),
      later(None),
      later(Some(8)),
      get(Future.fromSuspend(t.repeat())),
      get(Future.fromSuspend(t.repeat(5)))
    ).mkString("|")
  }
}
