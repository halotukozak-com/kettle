package kettle.consumer.declaredwinssuspend

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.race
import kotlin.coroutines.EmptyCoroutineContext
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    List(
      await(Future.fromSuspend(race(() => 1, () => "x"))),
      await(Future.fromSuspend(race(EmptyCoroutineContext.INSTANCE, () => 2L, () => true)))
    ).mkString("|")
  }
}
