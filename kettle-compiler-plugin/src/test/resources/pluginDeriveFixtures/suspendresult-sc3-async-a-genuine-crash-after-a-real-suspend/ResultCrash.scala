package kettle.consumer.suspendresult
import kettle.sample.{resultCrash, Gate}
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object ResultCrash {
  def run: String = {
    val gate = new Gate()
    val f = Future.fromSuspend(resultCrash(gate))
    val completedOnReturn = f.isCompleted
    gate.open()
    val e = Await.result(f.failed, 10.seconds)
    s"$completedOnReturn:${e.getClass.getName}:${e.getMessage}"
  }
}
