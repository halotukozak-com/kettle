package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object RepoLater {
  def run: String = {
    val gate = new Gate()
    val r: Repo = new CachedRepo()
    val f = Future.fromSuspend(r.loadLater(gate, "k"))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
