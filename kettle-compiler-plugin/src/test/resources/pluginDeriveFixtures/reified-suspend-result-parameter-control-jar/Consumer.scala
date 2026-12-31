package kettle.consumer.resultparam

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.resultparam.{five, unwrap}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  def run: String = Await.result(Future.fromSuspend(unwrap[String](five())), 10.seconds)
}
