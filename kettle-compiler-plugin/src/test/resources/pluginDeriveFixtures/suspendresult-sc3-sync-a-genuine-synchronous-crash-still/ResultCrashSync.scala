package kettle.consumer.suspendresult
import kettle.sample.resultCrashSync
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object ResultCrashSync {
  def run: String = {
    val f = Future.fromSuspend(resultCrashSync())
    val completedOnReturn = f.isCompleted
    val e = Await.result(f.failed, Duration.Inf)
    s"$completedOnReturn:${e.getClass.getName}:${e.getMessage}"
  }
}
