package halotukozak.kettle.runtime

import kotlin.`Result$Failure` as KResultFailure
import kotlin.coroutines.Continuation

import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success}

// The raw CPS shape a compiled Kotlin `suspend fun` reduces to.
type Suspend[T] = Continuation[T] ?=> T | CoroutineSuspended

// Builds the Function2 a real Kotlin suspend-lambda parameter (FlowKt.onEach's action, etc.) expects. The
// wildcard return type matches the contravariant bounds Kotlin's own derived signature carries; a plain
// Function2[T, Continuation[R], Any] fails to satisfy it without a cast at the call site.
def suspend[T, R](
  block: T => Suspend[R],
): kotlin.jvm.functions.Function2[? >: T, ? >: Continuation[? >: R], ?] =
  (value: T, continuation: Continuation[? >: R]) => block(value)(using continuation)

// The same bridge as [suspend], for a two-value-parameter suspend lambda (FlowKt.scan/runningFold's
// accumulator, Flow.combine's 2-flow transform) -- a real Function3 CPS shape, not Function2.
def suspend2[T1, T2, R](
  block: (T1, T2) => Suspend[R],
): kotlin.jvm.functions.Function3[? >: T1, ? >: T2, ? >: Continuation[? >: R], ?] =
  (v1: T1, v2: T2, continuation: Continuation[? >: R]) => block(v1, v2)(using continuation)

// The same bridge as [suspend], for a three-value-parameter suspend lambda (Flow.combine's 3-flow
// transform) -- a real Function4 CPS shape.
def suspend3[T1, T2, T3, R](
  block: (T1, T2, T3) => Suspend[R],
): kotlin.jvm.functions.Function4[? >: T1, ? >: T2, ? >: T3, ? >: Continuation[? >: R], ?] =
  (v1: T1, v2: T2, v3: T3, continuation: Continuation[? >: R]) => block(v1, v2, v3)(using continuation)

// The mirror of [Future.fromSuspend]: lets plain Scala code IMPLEMENT a derived suspend member (e.g.
// FlowCollector.emit) by returning an existing Future instead of hand-writing raw CPS against
// Continuation directly. Completes synchronously (no real suspension) when `future` already has a value;
// otherwise registers a callback that resumes the ambient Continuation and returns CoroutineSuspended.
// `parasitic` by default -- the continuation resumes directly on whichever thread completes `future`,
// matching a real suspend fun's own thread-affinity (no extra dispatch unless the caller asks for one).
extension [T](future: Future[T])
  def toSuspend(using ec: ExecutionContext = ExecutionContext.parasitic): Suspend[T] =
    continuation ?=>
      future.value match
        case Some(Success(value)) => value
        case Some(Failure(e)) => throw e
        case None =>
          future.onComplete:
            case Success(value) => continuation.resumeWith(value.asInstanceOf[Object])
            case Failure(e) => continuation.resumeWith(new KResultFailure(e))
          CoroutineSuspended.instance
