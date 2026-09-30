package dev.kettle.coroutines

import dev.kettle.runtime.{Continuation, CoroutineSuspended}
import kotlinx.coroutines.flow.FlowKt

extension [T](flow: Flow[T])
  def onEach(block: T => Continuation[Unit] ?=> Unit | CoroutineSuspended): Flow[T] =
    FlowKt.onEach(
      flow,
      FlowOperatorBlock[T, Unit](block)
        .asInstanceOf[kotlin.jvm.functions.Function2[? >: T, ? >: kotlin.coroutines.Continuation[? >: kotlin.Unit], ?]],
    )
