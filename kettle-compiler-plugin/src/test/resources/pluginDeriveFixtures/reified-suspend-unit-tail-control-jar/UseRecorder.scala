package kettle.consumer.unittail

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.unittail.recordKind

import scala.concurrent.Future

object UseRecorder {
  def run: Future[kotlin.Unit] = Future.fromSuspend(recordKind[String]("a"))
}
