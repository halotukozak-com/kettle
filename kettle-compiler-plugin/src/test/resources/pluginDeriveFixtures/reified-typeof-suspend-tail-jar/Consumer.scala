package kettle.consumer.reifiedtypeofsuspend

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.responder.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def await(f: Future[String]): String = Await.result(f, 10.seconds)

  def run: String = List(
    await(Future.fromSuspend(respondOr[String]("x", "s"))) == expectedString("x"),
    await(Future.fromSuspend(respondOr[String](Integer.valueOf(1), "s"))) == expectedString(Integer.valueOf(1)),
    await(Future.fromSuspend(respondOr[Int](Integer.valueOf(1), "i"))) == expectedInt(Integer.valueOf(1))
  ).mkString("|")
}
