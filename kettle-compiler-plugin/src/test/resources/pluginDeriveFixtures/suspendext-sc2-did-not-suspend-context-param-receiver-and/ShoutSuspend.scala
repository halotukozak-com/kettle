package kettle.consumer.suspend
import kettle.sample.{Logger, shoutSuspend}
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object ShoutSuspend {
  def run: String = {
    given Logger = new Logger { def log(msg: String): Unit = () }
    val f = Future.fromSuspend("bob".shoutSuspend())
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, Duration.Inf)}"
  }
}
