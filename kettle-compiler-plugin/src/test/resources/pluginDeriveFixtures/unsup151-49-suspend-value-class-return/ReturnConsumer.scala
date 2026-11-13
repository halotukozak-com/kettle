package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object ReturnConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val immediate = get(Future.fromSuspend(load(2))).value
    val gate = new Gate()
    val later = Future.fromSuspend(loadLater(gate, 3))
    val completedOnReturn = later.isCompleted
    gate.open()
    val resumed = get(later).value
    val member = get(Future.fromSuspend(new Holder(2.5).scaled(4))).value
    s"$immediate|$completedOnReturn:$resumed|$member|${get(Future.fromSuspend(plainInt()))}|${get(Future.fromSuspend(plainString()))}"
  }
}
