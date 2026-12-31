package kettle.consumer.capturedis

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.capturedis.{argumentAndCheck, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  def run: String = {
    val result = Future.fromSuspend(argumentAndCheck[String]("s"))
    release(9)
    Await.result(result, 10.seconds)
  }
}
