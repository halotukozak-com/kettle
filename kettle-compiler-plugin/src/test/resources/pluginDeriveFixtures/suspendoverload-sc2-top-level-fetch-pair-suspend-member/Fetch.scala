package kettle.consumer.suspend
import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Fetch {
  def run: String = {
    val plain = fetch(5)
    val gate = new Gate()
    val f = Future.fromSuspend(fetch(5, gate))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$plain|$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
