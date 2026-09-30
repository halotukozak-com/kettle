package dev.kettle.coroutines

import dev.kettle.runtime.{Continuation, CoroutineSuspended}
import kotlin.coroutines.{CoroutineContext, EmptyCoroutineContext}
import kotlinx.coroutines.{BuildersKt, CoroutineStart}

// Calls the plain overloads with Scala-side defaults; the kotlinc-synthesized $default bridges are not derived.
extension (scope: CoroutineScope) {
  def launch(
    context: CoroutineContext = EmptyCoroutineContext.INSTANCE,
    start: CoroutineStart = CoroutineStart.DEFAULT,
  )(
    block: Continuation[Unit] ?=> Unit | CoroutineSuspended,
  ): Job =
    BuildersKt.launch(scope, context, start, ReverseSuspendBlock(block))

  def async[T](
    context: CoroutineContext = EmptyCoroutineContext.INSTANCE,
    start: CoroutineStart = CoroutineStart.DEFAULT,
  )(
    block: Continuation[T] ?=> T | CoroutineSuspended,
  ): Deferred[T] =
    BuildersKt.async(scope, context, start, ReverseSuspendBlock(block)).asInstanceOf[Deferred[T]]
}
