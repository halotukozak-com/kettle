package dev.kettle.runtime

import kotlin.Result
import kotlin.coroutines.{CoroutineContext, EmptyCoroutineContext}

import java.util.logging.Logger
import scala.concurrent.{Future, Promise}
import scala.util.{Failure, Success, Try}

final class FutureContinuation[T] extends Continuation[T]:
  private val promise = Promise[T]()

  def future: Future[T] = promise.future

  override def getContext: CoroutineContext = EmptyCoroutineContext.INSTANCE

  // kotlin.Result is an inline class: a success arrives as the bare value, a failure as a Result.Failure box.
  override def resumeWith(result: Any): Unit = result match
    case failure: Result.Failure => complete(Failure(failure.exception))
    case value: T @unchecked => complete(Success(value))

  // Kotlin does not enforce single resumption. The first outcome wins; any later one is logged as a warning
  // and dropped, never thrown back into whichever thread delivered it.
  // A Unit-returning suspend fun resumes with Kotlin's own Unit singleton; Scala callers expect ().
  private[runtime] def complete(outcome: Try[T]): Unit =
    val normalized = outcome match
      case Success(value) if value.asInstanceOf[AnyRef] eq kotlin.Unit.INSTANCE => Success(().asInstanceOf[T])
      case other => other
    if !promise.tryComplete(normalized) then
      FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome $normalized")

object FutureContinuation:
  private val log = Logger.getLogger(classOf[FutureContinuation[?]].getName)

extension (companion: Future.type)
  // Runs a raw CPS call. A returned value or a synchronous throw completes the future immediately; the
  // COROUTINE_SUSPENDED sentinel leaves completion to a later resumeWith.
  //
  // `call` is a context function: a derived suspend facade takes its Continuation as a `using` clause, so
  // a Scala caller can write `Future.fromSuspend(myDerivedSuspendFun(args))` with the Continuation supplied
  // ambiently, instead of threading it by hand. Erases to the same scala.Function1 shape as a plain
  // function, so Kotlin callers (which can't express `given`) are unaffected either way.
  def fromSuspend[T](call: Continuation[T] ?=> T | CoroutineSuspended): Future[T] =
    given continuation: FutureContinuation[T] = FutureContinuation[T]()
    Try(call) match
      case Success(CoroutineSuspended()) => ()
      case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))
    continuation.future
