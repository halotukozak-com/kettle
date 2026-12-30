package kettle.consumer.loopy

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.loopy.probe

import scala.concurrent.Future

object UseProbe {
  def run: Future[String] = Future.fromSuspend(probe[String]("a", 3))
}
