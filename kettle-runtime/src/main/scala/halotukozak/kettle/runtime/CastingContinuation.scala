package halotukozak.kettle.runtime

import kotlin.`Result$Failure` as KResultFailure
import kotlin.coroutines.{Continuation, CoroutineContext}

import scala.annotation.targetName

/**
 * The continuation a derived `suspend inline reified` function hands its callee in place of its own, so that `callee(...)
 * as T` casts the value of a suspension that resumes later too, as the Kotlin-inlined body does.
 *
 * A success is cast to the boxed class of `T`; a failed cast resumes the delegate with the `ClassCastException`, which
 * is where Kotlin throws it. A failure from the callee passes through unchanged.
 */
final class CastingContinuation(delegate: Continuation[Object], target: Class[?]) extends Continuation[Object]:
  @targetName("getContext")
  override val context: CoroutineContext = delegate.context

  // The real JVM parameter is a raw Object: a success is the bare value, a failure a `Result$Failure` wrapper.
  override def resumeWith(result: Object): Unit =
    result match
      case failure: KResultFailure => delegate.resumeWith(failure)
      case value => delegate.resumeWith(CastingContinuation.castOrFail(value, target))

object CastingContinuation:
  /** The continuation to pass to the callee of a `suspend inline reified` function that casts the callee's result. */
  def wrap(delegate: Continuation[Object], target: Class[?]): Continuation[Object] =
    new CastingContinuation(delegate, target)

  /** The cast of a callee's direct return: `COROUTINE_SUSPENDED` goes up unchanged, the wrapper casts the resumed value. */
  def cast(value: Object, target: Class[?]): Object =
    value match
      case CoroutineSuspended() => value
      case _ => target.cast(value).asInstanceOf[Object]

  private def castOrFail(value: Object, target: Class[?]): Object =
    try target.cast(value).asInstanceOf[Object]
    catch case failure: ClassCastException => new KResultFailure(failure)
