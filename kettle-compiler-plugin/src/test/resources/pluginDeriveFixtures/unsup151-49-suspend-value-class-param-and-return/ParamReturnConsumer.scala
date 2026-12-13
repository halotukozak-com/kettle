package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object ParamReturnConsumer {
  def run: String = {
    val r = Await.result(Future.fromSuspend(addMeter(Meters(2.5))), 10.seconds)
    val o = Await.result(Future.fromSuspend(otherValueClassFixtureFunction()), 10.seconds)
    s"${r.value}|$o"
  }
}
