package dev.kettle.coroutines

import dev.kettle.runtime.{Continuation, CoroutineSuspended}

// onEach/filter/map-shaped operators' Function2 receives the EMITTED VALUE as its first argument -- unlike
// ReverseSuspendBlock's ignorable CoroutineScope receiver, this argument must be threaded to the block, not
// discarded.
final class FlowOperatorBlock[T, R](block: T => Continuation[R] ?=> R | CoroutineSuspended)
    extends kotlin.jvm.functions.Function2[AnyRef, AnyRef, AnyRef]:
  override def invoke(value: AnyRef, continuation: AnyRef): AnyRef =
    block(value.asInstanceOf[T])(using continuation.asInstanceOf[Continuation[R]]).asInstanceOf[AnyRef]
