package kettle.consumer.suspendresult
import kettle.sample.resultOkSync
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object ResultOkSync {
  def run: String = {
    val f = Future.fromSuspend(resultOkSync(41))
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, Duration.Inf).toString}"
  }
}
