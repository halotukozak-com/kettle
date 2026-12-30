package kettle.consumer.tailmix

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.tailmix.probe

import scala.concurrent.Future

object UseProbe {
  def run: Future[Int] = Future.fromSuspend(probe[String]("a", 1))
}
