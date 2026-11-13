package kettle.consumer.vcmsuspend

import kettle.sample.Meters
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    val m = Meters(2.0)
    Await.result(Future.fromSuspend(m.add(3)), Duration.Inf).toString
  }
}
