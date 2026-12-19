package kettle.consumer.describer

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.describer.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def await(f: Future[String]): String = Await.result(f, 10.seconds)

  def run: String = List(
    await(Future.fromSuspend(describe[String]("x"))) == expectedString("x"),
    await(Future.fromSuspend(describe[Int]("y"))) == expectedInt("y"),
    await(Future.fromSuspend(describe[Int]("z", 7))) == expectedCoded("z", 7)
  ).mkString("|")
}
