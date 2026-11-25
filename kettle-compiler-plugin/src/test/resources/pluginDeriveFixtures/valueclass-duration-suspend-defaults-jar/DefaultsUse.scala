package kettle.consumer.durationsuspenddefaults

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Sleeper, delayed, pace, resumedLater, tagged}
import kotlin.time.{DurationUnit, toDuration}
import scala.concurrent.{Await, Future}

object DefaultsUse:
  private def get[A](future: Future[A]): A = Await.result(future, scala.concurrent.duration.Duration.Inf)

  def run: String =
    val ms = 1500L.toDuration(DurationUnit.MILLISECONDS)
    val sleeper = new Sleeper("s")
    List(
      get(Future.fromSuspend(pace(5L))),
      get(Future.fromSuspend(pace(5L, false))),
      get(Future.fromSuspend(pace(ms))),
      get(Future.fromSuspend(pace(ms, false))),
      get(Future.fromSuspend(delayed("a"))),
      get(Future.fromSuspend(delayed("b", ms))),
      get(Future.fromSuspend(delayed("c", ms, 3))),
      get(Future.fromSuspend(resumedLater(ms))),
      get(Future.fromSuspend(resumedLater(ms, "r"))),
      get(Future.fromSuspend(tagged(ms)())),
      get(Future.fromSuspend(tagged(ms)("x"))),
      get(Future.fromSuspend(sleeper.nap(ms))),
      get(Future.fromSuspend(sleeper.nap(ms, 5))),
    ).mkString("|")
