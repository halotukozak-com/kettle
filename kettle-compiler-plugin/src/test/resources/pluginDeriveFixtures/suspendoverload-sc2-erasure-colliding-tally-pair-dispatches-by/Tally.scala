package kettle.consumer.suspend
import kettle.sample.*
import java.util.{List as JList}
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Tally {
  def run: String = {
    val plain = tally(JList.of("a", "b", "c"))
    val f = Future.fromSuspend(tally(JList.of(1, 2, 3)))
    s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
  }
}
