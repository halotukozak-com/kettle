package kettle.consumer.castbound

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.castbound.probe

import scala.concurrent.Future

object UseProbe {
  def run: Future[String] = Future.fromSuspend(probe[Integer]("a"))
}
