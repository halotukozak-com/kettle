package kettle.consumer.suspend

import kettle.sample.Meters
import kettle.sample.scaleMeters
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object ReturnDefaultConsumer {
  def run: String = {
    val a = Await.result(Future.fromSuspend(scaleMeters(Meters(2.5))), 10.seconds)
    val b = Await.result(Future.fromSuspend(scaleMeters(Meters(2.5), 4)), 10.seconds)
    s"${a.value}|${b.value}"
  }
}
