package kettle.consumer.cloneliteral

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.cloneliteral.{release, sameLiteral}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  def run: String = {
    val result = Future.fromSuspend(sameLiteral[Int]())
    release(1)
    Await.result(result, 10.seconds).toString
  }
}
