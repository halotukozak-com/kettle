package halotukozak.kettle.runtime

import kotlin.`Result$Failure` as KResultFailure
import kotlin.coroutines.{Continuation, CoroutineContext}

import scala.annotation.targetName

/**
 * The continuation a derived `suspend inline reified` function hands its callee in place of its own, so that a function
 * that calls a suspending lambda, drops its result and returns a value it held before the call gives that value to
 * its caller when the lambda resumes later, as the Kotlin-inlined body does.
 *
 * A success resumes the delegate with the value held; a failure from the callee passes through unchanged.
 */
final class ReplacingContinuation(delegate: Continuation[Object]) extends Continuation[Object]:
  @targetName("getContext")
  override val context: CoroutineContext = delegate.context

  private var held: Object = null

  // The real JVM parameter is a raw Object: a success is the bare value, a failure a `Result$Failure` wrapper.
  override def resumeWith(result: Object): Unit =
    result match
      case failure: KResultFailure => delegate.resumeWith(failure)
      case _ => delegate.resumeWith(held)

object ReplacingContinuation:
  /** The continuation the variant keeps in place of its own, which resumes the caller with the value it holds. */
  def wrap(delegate: Continuation[Object]): Continuation[Object] =
    new ReplacingContinuation(delegate)

  /** Remembers [[value]] for the suspension that is about to start, and hands back the same continuation. */
  def hold(continuation: Continuation[Object], value: Object): Continuation[Object] =
    continuation match
      case replacing: ReplacingContinuation => replacing.held = value
      case _ => ()
    continuation

  /** What the variant returns after the call: `COROUTINE_SUSPENDED` goes up unchanged, a direct return is [[value]]. */
  def result(returned: Object, value: Object): Object =
    returned match
      case CoroutineSuspended() => returned
      case _ => value
