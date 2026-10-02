package dev.kettle.runtime

import kotlin.coroutines.Continuation

// The raw CPS shape a compiled Kotlin `suspend fun` reduces to.
type Suspend[T] = Continuation[T] ?=> T | CoroutineSuspended

// Builds the Function2 a real Kotlin suspend-lambda parameter (FlowKt.onEach's action, etc.) expects. The
// wildcard return type matches the contravariant bounds Kotlin's own derived signature carries; a plain
// Function2[T, Continuation[R], Any] fails to satisfy it without a cast at the call site.
def suspend[T, R](
  block: T => Suspend[R],
): kotlin.jvm.functions.Function2[? >: T, ? >: Continuation[? >: R], ?] =
  (value: T, continuation: Continuation[? >: R]) => block(value)(using continuation)
