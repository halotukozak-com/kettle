package kettle.consumer.casecompanionsuspend

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Cells, Shade}
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    List(
      await(Future.fromSuspend(Cells.`new`(2, (i: Int) => i * 10))).items.toString,
      await(Future.fromSuspend(Cells.`new`(2, "a"))).items.toString,
      await(Future.fromSuspend(Cells.`new`("x", "y", "z"))).items.toString,
      await(Future.fromSuspend(Cells.empty[Int]())).items.toString,
      Cells.tryOf(5).toString,
      await(Future.fromSuspend(Shade.pick(true))).toString,
      Shade.tryPick(false).toString
    ).mkString("|")
  }
}
