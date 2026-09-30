package dev.kettle.coroutines

import dev.kettle.runtime.{Continuation, CoroutineSuspended}

// Flow.collect is an ordinary, undereived suspend function; the continuation is passed explicitly, exactly
// like TestCoroutines.delay's own call into the undereived DelayKt.delay. Named `collectFlow`, not `collect`:
// once a real member of a given name exists on the receiver's type (the real, undereived Flow interface
// declares `collect(FlowCollector, Continuation)`), Scala resolves the dot-call against that member and never
// falls back to extension search, regardless of whether the call's argument list actually fits that member --
// an identically-named extension would be permanently unreachable by ordinary dot syntax. `collectFlow` is not
// a real member name, so extension resolution applies normally.
extension [T](flow: Flow[T])
  def collectFlow(body: T => Continuation[Unit] ?=> Unit | CoroutineSuspended)(
      using continuation: Continuation[Unit],
  ): Unit | CoroutineSuspended =
    flow.collect(ScalaFlowCollector[T](body), continuation.asInstanceOf[kotlin.coroutines.Continuation[Any]]) match
      case CoroutineSuspended() => CoroutineSuspended.instance
      case _                    => ()
