package kettle.consumer.suspendresult
import kettle.sample.{Gate, resultOk}
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object ResultOk {
  def run: String = {
    val gate = new Gate()
    val f = Future.fromSuspend(resultOk(41, gate))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${Await.result(f, 10.seconds).toString}"
  }
}
