package kettle.consumer.coroutines

import halotukozak.kettle.runtime.*
import kotlin.coroutines.Continuation
import kotlinx.coroutines.DelayKt

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object DelayProbe:
  def run: String =
    val started = System.nanoTime()
    val future = Future.fromSuspend[kotlin.Unit]:
      DelayKt.delay(30L, summon[Continuation[kotlin.Unit]]).asInstanceOf[kotlin.Unit | CoroutineSuspended]
    Await.result(future, 5.seconds)
    val elapsedMillis = (System.nanoTime() - started) / 1000000
    if elapsedMillis >= 25 then "resumed after delay" else s"resumed too early: $elapsedMillis ms"
