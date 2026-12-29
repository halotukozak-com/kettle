package kettle.consumer.suspendobjectvalueclass

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Ctx, Id, Tally}
import scala.concurrent.duration.Duration
import scala.concurrent.{Await, Future}

object Consumer {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String = {
    given Ctx = new Ctx(100)
    val positional = get(Future.fromSuspend(Tally.total(Id(7), 5, Array[Int](1, 2), (i: Int) => i + 1))).raw
    val named = get(Future.fromSuspend(Tally.total(x = Id(7), d = 5, rest = Array[Int](1, 2), block = (i: Int) => i + 1))).raw
    val omitted = get(Future.fromSuspend(Tally.total(x = Id(7), rest = Array[Int](1, 2), block = (i: Int) => i + 1))).raw
    val emptyVararg = get(Future.fromSuspend(Tally.total(Id(7), 5, Array[Int](), (i: Int) => i + 1))).raw
    s"$positional|$named|$omitted|$emptyVararg"
  }
}
