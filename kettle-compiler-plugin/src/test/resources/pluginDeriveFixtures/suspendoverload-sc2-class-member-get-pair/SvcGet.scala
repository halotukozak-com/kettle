package kettle.consumer.suspend
import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object SvcGet {
  def run: String = {
    val s = new Svc(40)
    val plain = s.get()
    val f = Future.fromSuspend(s.get(2))
    s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
  }
}
