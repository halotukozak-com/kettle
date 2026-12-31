package kettle.consumer.nullloop

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.nullloop.{loopCarried, release}

import scala.concurrent.Future

object Consume {
  def run: Future[String] = Future.fromSuspend(("a"))
}
