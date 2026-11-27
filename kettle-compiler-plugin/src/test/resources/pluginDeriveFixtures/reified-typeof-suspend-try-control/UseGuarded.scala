package kettle.consumer.guarded

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.guarded.guarded

import scala.concurrent.Future

object UseGuarded {
  def run: Future[String] = Future.fromSuspend(guarded[String]("a"))
}
