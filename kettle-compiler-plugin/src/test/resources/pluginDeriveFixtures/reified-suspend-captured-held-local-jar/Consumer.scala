package kettle.consumer.capturedlocal

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.capturedlocal.{argumentAfterWait, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  def run: String = {
    val result = Future.fromSuspend(argumentAfterWait[String]())
    release(8)
    Await.result(result, 10.seconds)
  }
}
