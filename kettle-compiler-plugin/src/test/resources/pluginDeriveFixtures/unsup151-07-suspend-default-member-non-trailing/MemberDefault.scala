package kettle.consumer.suspend

import kettle.sample.Mailer
import kettle.sample.mid
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object MemberDefault {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String = {
    val m = new Mailer("m")
    List(
      get(Future.fromSuspend(mid("B"))),
      get(Future.fromSuspend(mid(5, "B"))),
      get(Future.fromSuspend(mid("B", 7))),
      get(Future.fromSuspend(m.send("x"))),
      get(Future.fromSuspend(m.send("x", "s"))),
      get(Future.fromSuspend(m.mid("B"))),
      get(Future.fromSuspend(m.mid(5, "B")))
    ).mkString("|")
  }
}
