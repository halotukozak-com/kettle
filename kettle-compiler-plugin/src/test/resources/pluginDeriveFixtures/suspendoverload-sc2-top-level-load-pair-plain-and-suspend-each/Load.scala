package kettle.consumer.suspend
import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Load {
  def run: String = {
    val plain = load(7)
    val f = Future.fromSuspend(load(7, "x"))
    s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
  }
}
