package kettle.consumer.vcsuspendresult

import kettle.sample.Distance
import kettle.sample.Gate
import kettle.sample.failResult
import kettle.sample.okResult
import kettle.sample.show
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object Consumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def later: String = {
    val gate = new Gate()
    val f = Future.fromSuspend(Distance(7).later(gate, okResult(4)))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${get(f)}"
  }

  def run: String = {
    val d = Distance(7)
    List(
      get(Future.fromSuspend(d.param(okResult(1)))),
      get(Future.fromSuspend(d.param(failResult()))),
      get(Future.fromSuspend(d.param(okResult(1), 100))),
      show(get(Future.fromSuspend(d.ret(3)))),
      show(get(Future.fromSuspend(d.ret(-1)))),
      show(get(Future.fromSuspend(d.both(okResult(2))))),
      show(get(Future.fromSuspend(d.both(failResult())))),
      get(Future.fromSuspend(d.withDefault(okResult(5)))),
      get(Future.fromSuspend(d.withDefault(2, okResult(5)))),
      later
    ).mkString("|")
  }
}
