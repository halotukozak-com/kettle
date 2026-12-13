package kettle.consumer.coroutines

import halotukozak.kettle.runtime.fromSuspend
import kotlin.time.{DurationUnit, toDuration}
import kotlinx.coroutines.delay

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object DelayProbe:
  def run: String =
    val started = System.nanoTime()
    Await.result(Future.fromSuspend(delay(30L.toDuration(DurationUnit.MILLISECONDS))), 5.seconds)
    val elapsedMillis = (System.nanoTime() - started) / 1000000
    if elapsedMillis >= 25 then "resumed after delay" else s"resumed too early: $elapsedMillis ms"
