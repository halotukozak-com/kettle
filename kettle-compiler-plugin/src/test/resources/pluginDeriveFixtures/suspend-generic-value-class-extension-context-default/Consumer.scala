package kettle.consumer.suspendgenericvalueclassextension

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Box, Ctx, shift}
import scala.concurrent.duration.Duration
import scala.concurrent.{Await, Future}

object Consumer {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String = {
    given Ctx = new Ctx(100)
    val subject = Box[Int](7)
    val positional = get(Future.fromSuspend(subject.shift(1, 5, (i: Int) => i + 1))).value
    val named = get(Future.fromSuspend(subject.shift(p = 1, d = 5, block = (i: Int) => i + 1))).value
    val omitted = get(Future.fromSuspend(subject.shift(p = 1, block = (i: Int) => i + 1))).value
    s"$positional|$named|$omitted"
  }
}
