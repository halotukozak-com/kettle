package kettle.consumer.describer

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.describer.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def await(f: Future[Unit]): Unit = Await.result(f, 10.seconds)

  def run: String = {
    await(Future.fromSuspend(report[String]("x", "v")))
    val omitted = lastReport() == expectedString("x", "v")
    await(Future.fromSuspend(report[Int]("y", 1, 7)))
    val supplied = lastReport() == expectedCoded("y", 1, 7)
    List(omitted, supplied).mkString("|")
  }
}
