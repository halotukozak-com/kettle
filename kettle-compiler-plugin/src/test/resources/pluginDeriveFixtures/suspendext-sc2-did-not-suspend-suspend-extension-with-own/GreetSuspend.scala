package kettle.consumer.suspend
import kettle.sample.greetSuspend
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.Duration

object GreetSuspend {
  def run: String = {
    val f = Future.fromSuspend("bob".greetSuspend("hello"))
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, Duration.Inf)}"
  }
}
