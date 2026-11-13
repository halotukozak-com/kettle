package kettle.consumer.suspendresult
import kettle.sample.{resultFail, Gate}
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object ResultFail {
  def run: String = {
    val gate = new Gate()
    val f = Future.fromSuspend(resultFail(gate))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${Await.result(f, 10.seconds).toString}"
  }
}
