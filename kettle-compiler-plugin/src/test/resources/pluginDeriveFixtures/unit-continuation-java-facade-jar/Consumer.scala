package kettle.consumer.unitcontinuation

import halotukozak.kettle.runtime.*
import kettle.sample.CallbacksKt
import kotlin.coroutines.Continuation
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    // CallbacksKt is read from the class file, whose signature says `Continuation[? >: kotlin.Unit]`.
    val inBlock = Future.fromSuspend[Unit]:
      CallbacksKt.resumeLater(summon[Continuation[kotlin.Unit]])
      CoroutineSuspended.instance
    Await.result(inBlock, Duration.Inf)

    val continuation = new FutureContinuation[Unit]()
    given Continuation[Unit] = continuation
    CallbacksKt.resumeLater(summon[Continuation[kotlin.Unit]])
    Await.result(continuation.future, Duration.Inf)
    "resumed"
  }
}
