package kettle.consumer.suspendvararg

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.suspendvararg.{kind}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  def run: String = Await.result(Future.fromSuspend(kind[String]("a", "b")), 10.seconds)
}
