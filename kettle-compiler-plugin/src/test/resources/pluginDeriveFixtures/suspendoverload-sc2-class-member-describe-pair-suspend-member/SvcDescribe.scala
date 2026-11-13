package kettle.consumer.suspend
import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object SvcDescribe {
  def run: String = {
    val s = new Svc(40)
    val plain = s.describe()
    val gate = new Gate()
    val f = Future.fromSuspend(s.describe(gate))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$plain|$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
