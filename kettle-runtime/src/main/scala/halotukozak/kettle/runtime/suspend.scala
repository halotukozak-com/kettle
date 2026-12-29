package halotukozak.kettle.runtime

import kotlin.`Result$Failure` as KResultFailure
import kotlin.coroutines.Continuation

import scala.language.implicitConversions
import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success}

// The raw CPS shape a compiled Kotlin `suspend fun` reduces to.
type Suspend[T] = Continuation[T] ?=> T | CoroutineSuspended

// Builds the FunctionN a real Kotlin suspend-lambda parameter (Flow.onEach's action, etc.) expects. Two shapes of that
// parameter exist side by side. A derived extension such as `flow.onEach(...)` asks for the exact
// `Function2[T, Continuation[R], Object]`; a static `FlowKt.onEach(flow, ...)` read from the class file asks for the
// wildcard `Function2[? >: T, ? >: Continuation[? >: R], ?]`, which the exact type does not satisfy because
// `Continuation[R]` is not a supertype of `Continuation[? >: R]`. The result has both types, so it fits either call.
// Scala infers `T` as `Any` from the intersection, so the lambda names its parameter type: `suspend { (v: Int) => ... }`.
type SuspendFunction[T, R] =
  kotlin.jvm.functions.Function2[T, Continuation[R], Object] &
    kotlin.jvm.functions.Function2[? >: T, ? >: Continuation[? >: R], ?]

// Views of a plain Scala function as one returning `Suspend`. A lambda with no parameter or an annotated one is typed
// before overload resolution and so reaches the `A => Suspend[R]` overload as `A => R`; these views close that gap.
implicit def scalaFunction0ToSuspend[R](f: () => R): () => Suspend[R] = () => f()

implicit def scalaFunction1ToSuspend[A, R](f: A => R): A => Suspend[R] = a => f(a)

implicit def scalaFunction2ToSuspend[A, B, R](f: (A, B) => R): (A, B) => Suspend[R] = (a, b) => f(a, b)

implicit def scalaFunction3ToSuspend[A, B, C, R](f: (A, B, C) => R): (A, B, C) => Suspend[R] = (a, b, c) => f(a, b, c)

// A Scala lambda that returns `()` hands Kotlin a `BoxedUnit`; a Kotlin caller expects `kotlin.Unit`.
private def kotlinResult(result: Any): Object = result match
  case _: scala.runtime.BoxedUnit => kotlin.Unit
  case other => other.asInstanceOf[Object]

// The same bridge as [suspend], for a suspend lambda without value parameters -- a real Function1 CPS shape.
type SuspendFunction0[R] =
  kotlin.jvm.functions.Function1[Continuation[R], Object] & kotlin.jvm.functions.Function1[? >: Continuation[? >: R], ?]

def suspend0[R](block: () => Suspend[R]): SuspendFunction0[R] =
  new kotlin.jvm.functions.Function1[Continuation[R], Object]:
    override def invoke(continuation: Continuation[R]): Object =
      kotlinResult(block()(using continuation))
  .asInstanceOf[SuspendFunction0[R]]

def suspend[T, R](block: T => Suspend[R]): SuspendFunction[T, R] =
  new kotlin.jvm.functions.Function2[T, Continuation[R], Object]:
    override def invoke(value: T, continuation: Continuation[R]): Object =
      kotlinResult(block(value)(using continuation))
  .asInstanceOf[SuspendFunction[T, R]]

// The same bridge as [suspend], for a two-value-parameter suspend lambda (FlowKt.scan/runningFold's
// accumulator, Flow.combine's 2-flow transform) -- a real Function3 CPS shape, not Function2.
type SuspendFunction2[T1, T2, R] =
  kotlin.jvm.functions.Function3[T1, T2, Continuation[R], Object] &
    kotlin.jvm.functions.Function3[? >: T1, ? >: T2, ? >: Continuation[? >: R], ?]

def suspend2[T1, T2, R](block: (T1, T2) => Suspend[R]): SuspendFunction2[T1, T2, R] =
  new kotlin.jvm.functions.Function3[T1, T2, Continuation[R], Object]:
    override def invoke(v1: T1, v2: T2, continuation: Continuation[R]): Object =
      kotlinResult(block(v1, v2)(using continuation))
  .asInstanceOf[SuspendFunction2[T1, T2, R]]

// The same bridge as [suspend], for a three-value-parameter suspend lambda (Flow.combine's 3-flow
// transform) -- a real Function4 CPS shape.
type SuspendFunction3[T1, T2, T3, R] =
  kotlin.jvm.functions.Function4[T1, T2, T3, Continuation[R], Object] &
    kotlin.jvm.functions.Function4[? >: T1, ? >: T2, ? >: T3, ? >: Continuation[? >: R], ?]

def suspend3[T1, T2, T3, R](block: (T1, T2, T3) => Suspend[R]): SuspendFunction3[T1, T2, T3, R] =
  new kotlin.jvm.functions.Function4[T1, T2, T3, Continuation[R], Object]:
    override def invoke(v1: T1, v2: T2, v3: T3, continuation: Continuation[R]): Object =
      kotlinResult(block(v1, v2, v3)(using continuation))
  .asInstanceOf[SuspendFunction3[T1, T2, T3, R]]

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
