package kettle.consumer.membervarargdefault

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.*
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    given Ctx = new Ctx(9)
    val m = new Members(0)
    val more = Seq(5, 6)
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    List(
      m.scaled("a", 2, 3, 4),
      m.scaled("a", 2),
      m.scaled("a", 2, more*),
      m.scaled("a")(more*),
      m.scaled("a", 2, Array(7)),
      m.labelled("a", "u", 1, 2),
      m.labelled("a", "u"),
      m.labelled("a", 1, 2),
      m.labelled("a", more*),
      await(Future.fromSuspend(m.later("a", 1, 2, 3))),
      await(Future.fromSuspend(m.later("a", 1))),
      await(Future.fromSuspend(m.later("a")(more*))),
      new Members("abc", 2, 1, 2).base,
      new Members("abc", 2).base,
      new Members("abc")(more*).base
    ).mkString("|")
  }
}
