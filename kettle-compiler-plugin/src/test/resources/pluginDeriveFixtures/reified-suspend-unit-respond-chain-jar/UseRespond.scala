package kettle.consumer.respond

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.respond.{Call, release, respondWithType, sentValue}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseRespond {
  def run: String = {
    val sending = Future.fromSuspend(new Call().respondWithType[String]("ok", "body"))
    assert(!sending.isCompleted)
    release(7)
    Await.result(sending, 10.seconds)
    sentValue()
  }
}
