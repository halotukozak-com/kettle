package dev.kettle.coroutines

import dev.kettle.runtime.{Continuation, CoroutineSuspended}

// The compiled shape of a Kotlin `suspend CoroutineScope.() -> T`. Kotlin only ever calls the erased invoke; the
// block drives the continuation it is handed, returning the suspension sentinel when completion happens later.
final class ReverseSuspendBlock[T](block: Continuation[T] ?=> T | CoroutineSuspended)
    extends kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]:
  override def invoke(scope: AnyRef, continuation: AnyRef): AnyRef =
    block(using continuation.asInstanceOf[Continuation[T]]).asInstanceOf[AnyRef]
