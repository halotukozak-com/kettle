package kettle.consumer.stateful

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.stateful.probe

import scala.concurrent.Future

object UseProbe {
  def run: Future[String] = Future.fromSuspend(probe[String]("a", 1))
}
