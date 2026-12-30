package kettle.consumer.defaulted

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.defaulted.probe

import scala.concurrent.Future

object UseProbe {
  def run: Future[String] = Future.fromSuspend(probe[String]("a", 1))
}
