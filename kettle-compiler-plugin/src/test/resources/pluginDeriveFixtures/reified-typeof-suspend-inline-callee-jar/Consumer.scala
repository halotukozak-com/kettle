package kettle.consumer.fetcher

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.fetcher.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def await(f: Future[String]): String = Await.result(f, 10.seconds)

  def run: String = List(
    await(Future.fromSuspend(fetchNullable[String]())) == expectedString(),
    await(Future.fromSuspend(fetchNullable[Int]())) == expectedInt(),
    await(Future.fromSuspend(fetchTyped[Int]())) == expectedInt()
  ).mkString("|")
}
