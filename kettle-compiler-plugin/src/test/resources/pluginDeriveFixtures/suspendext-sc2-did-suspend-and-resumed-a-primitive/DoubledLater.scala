package kettle.consumer.suspend
import kettle.sample.{Gate, doubledLater}
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object DoubledLater {
  def run: String = {
    val gate = new Gate()
    val f = Future.fromSuspend(21.doubledLater(gate))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
