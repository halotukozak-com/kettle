package halotukozak.kettle.runtime

import kotlin.coroutines.Continuation

// Kettle types a `Unit` type argument as `scala.Unit`, while a Kotlin class that Scala reads from its class file keeps
// `Continuation[? >: kotlin.Unit]`. The type argument is erased and a continuation takes its result as an `Object`, so
// the continuation in scope serves both. This is a given and not a conversion: it applies only where a
// `Continuation[kotlin.Unit]` is searched for.
implicit def kotlinUnitContinuation(using continuation: Continuation[Unit]): Continuation[kotlin.Unit] =
  continuation.asInstanceOf[Continuation[kotlin.Unit]]
