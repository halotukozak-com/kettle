package kettle.consumer.suspendresult
import kettle.sample.resultFailSync
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object ResultFailSync {
  def run: String = {
    val f = Future.fromSuspend(resultFailSync(41))
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, Duration.Inf).toString}"
  }
}
