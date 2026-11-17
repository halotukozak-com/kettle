package halotukozak.kettle.coroutines

import halotukozak.kettle.runtime.{CoroutineSuspended, Suspend}
import kotlin.coroutines.{Continuation, CoroutineContext}
import kotlinx.coroutines.flow.{Flow, FlowCollector}

import scala.collection.mutable.ListBuffer

/**
 * Terminal operators on a derived [[Flow]] that hide the raw CPS plumbing (`summon[Continuation]`, the
 * `T | CoroutineSuspended` cast, a hand-written [[FlowCollector]] subclass per call site).
 *
 * Each helper is a real suspend call: the caller's continuation is passed through to `Flow.collect`, so
 * suspension and cancellation are the coroutine machinery's own. Collecting an unbounded flow never
 * returns, exactly like Kotlin's own `toList`; cancel the enclosing coroutine to stop it.
 */
extension [A](flow: Flow[A]) {

  /** Collects every element into an immutable Scala [[List]]. */
  def collectAll: Suspend[List[A]] =
    val buffer = ListBuffer.empty[A]
    collectWith(flow, a => buffer += a, _ => buffer.toList)

  /** Runs `body` for every element, in order. */
  def foreach(body: A => Unit): Suspend[Unit] =
    collectWith(flow, body, _ => ())

  /** Folds the elements left to right, starting from `z`. */
  def fold[R](z: R)(op: (R, A) => R): Suspend[R] =
    var acc = z
    collectWith(flow, a => acc = op(acc, a), _ => acc)
}

// Adapts the caller's Continuation[R] to the Continuation[Unit] that Flow.collect completes: a success is
// replaced by `result(())`, a failure (kotlin.Result.Failure) is forwarded untouched.
private final class MappedContinuation[R](outer: Continuation[R], result: () => R) extends Continuation[Unit]:
  override def getContext(): CoroutineContext = outer.getContext

  override def resumeWith(outcome: Object): Unit =
    outcome match
      case failure: kotlin.`Result$Failure` => outer.resumeWith(failure)
      case _ => outer.resumeWith(result().asInstanceOf[Object])

private def collectWith[A, R](flow: Flow[A], onElement: A => Unit, result: Unit => R): Suspend[R] =
  outer ?=>
    val collector = new FlowCollector[A]:
      override def emit(value: A)(using Continuation[Unit]): Unit | CoroutineSuspended =
        onElement(value)
    flow.collect(collector)(using MappedContinuation[R](outer, () => result(()))) match
      case CoroutineSuspended() => CoroutineSuspended.instance
      case _ => result(())
