package kettle.consumer.suspend
import kettle.sample.doubledSuspend
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object DoubledSuspend {
  def run: String = {
    val f = Future.fromSuspend(21.doubledSuspend())
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, Duration.Inf)}"
  }
}
