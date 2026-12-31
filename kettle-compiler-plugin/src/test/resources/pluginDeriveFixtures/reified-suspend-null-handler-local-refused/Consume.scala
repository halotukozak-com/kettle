package kettle.consumer.nullhandler

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.nullhandler.{handlerLocal, release}

import scala.concurrent.Future

object Consume {
  def run: Future[String] = Future.fromSuspend(("a"))
}
