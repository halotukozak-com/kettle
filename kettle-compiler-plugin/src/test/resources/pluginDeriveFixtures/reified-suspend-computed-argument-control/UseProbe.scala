package kettle.consumer.computed

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.computed.probe

import scala.concurrent.Future

object UseProbe {
  def run: Future[String] = Future.fromSuspend(probe[String]("a", 1))
}
