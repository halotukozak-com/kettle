package kettle.consumer.unitblock

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.unitblock.{recordTyped, recorded, release}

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
    val first = recordAndRelease(Future.fromSuspend(recordTyped[String]("a")))
    val second = recordAndRelease(Future.fromSuspend(recordTyped[Int]("b")))
    s"$first,$second|${recorded()}"
  }
}
