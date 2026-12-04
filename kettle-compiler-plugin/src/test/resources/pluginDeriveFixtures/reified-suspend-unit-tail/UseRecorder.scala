package kettle.consumer.unittail

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.unittail.{recordKind, recorded, release}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseRecorder {
  private def recordAndRelease(future: Future[?]): Boolean = {
    val waited = !future.isCompleted
    release()
    Await.result(future, 10.seconds)
    waited
  }

  def run: String = {
    val first = recordAndRelease(Future.fromSuspend(recordKind[String]("a")))
    val second = recordAndRelease(Future.fromSuspend(recordKind[String](Integer.valueOf(1))))
    s"$first,$second|${recorded()}"
  }
}
