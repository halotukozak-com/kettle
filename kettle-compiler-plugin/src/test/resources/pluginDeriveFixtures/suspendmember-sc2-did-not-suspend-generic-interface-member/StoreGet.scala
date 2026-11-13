package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object StoreGet {
  def run: String = {
    val store: Store[String] = new StringStore()
    val f = Future.fromSuspend(store.get(5))
    val completedOnReturn = f.isCompleted
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
