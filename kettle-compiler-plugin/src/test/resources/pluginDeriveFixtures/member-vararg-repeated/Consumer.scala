package kettle.consumer.memberrepeated

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.*
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    given Ctx = new Ctx(9)
    val m = new Members()
    val more = Seq(5, 6)
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    List(
      m.plain(1, 2, 3),
      m.plain(1),
      m.withContext(Id(1), 2, 3),
      m.withContext(Id(1)),
      m.withContext(Id(1), more*),
      await(Future.fromSuspend(m.later("a", 1, 2, 3))),
      await(Future.fromSuspend(m.later("a"))),
      await(Future.fromSuspend(m.later("a", more*)))
    ).mkString("|")
  }
}
