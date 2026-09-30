package dev.kettle.coroutines

import dev.kettle.runtime.{Continuation, CoroutineSuspended}

// FlowCollector.emit is an ordinary suspend interface method (a single abstract member), not a Function2
// lambda parameter like launch/async's block -- a Scala class extends it directly; the emitted value is an
// ordinary argument, not an erased-invoke argument. The body may itself suspend (compose with suspendThen),
// exactly like a launch/async block does.
final class ScalaFlowCollector[T](body: T => Continuation[Unit] ?=> Unit | CoroutineSuspended)
    extends FlowCollector[T]:
  override def emit(value: T, continuation: kotlin.coroutines.Continuation[? >: kotlin.Unit]): AnyRef =
    body(value)(using continuation.asInstanceOf[Continuation[Unit]]).asInstanceOf[AnyRef]
