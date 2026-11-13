package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object RepoBase {
  def run: String = {
    val r: Repo = new Repo()
    val f = Future.fromSuspend(r.load("k"))
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
