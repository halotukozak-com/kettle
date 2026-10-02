package dev.kettle.runtime

import kotlin.Result
import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}

import java.util.logging.Logger
import scala.concurrent.{Future, Promise}
import scala.util.{Failure, Success, Try}

final class FutureContinuation[T](ctx: CoroutineContext = EmptyCoroutineContext) extends Continuation[T]:
  private val promise = Promise[T]()

  def future: Future[T] = promise.future

  override val context: CoroutineContext = ctx

  override def resumeWith(result: Result[T]): Unit =
    if result.isFailure then complete(Failure(result.exceptionOrNull()))
    else complete(Success(result.getOrNull().asInstanceOf[T]))

  private[runtime] def complete(outcome: Try[T]): Unit =
    val normalized = outcome match
      case Success(kotlin.Unit()) => Success(().asInstanceOf[T])
      case other => other
    if !promise.tryComplete(normalized) then
      FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome $normalized")

object FutureContinuation:
  private val log = Logger.getLogger(classOf[FutureContinuation[?]].getName)

extension (companion: Future.type)
  def fromSuspend[T](call: Suspend[T])(using outer: CoroutineContext = EmptyCoroutineContext): Future[T] =
    val continuation: FutureContinuation[T] = FutureContinuation[T](outer)
    Try(call(using continuation)) match
      case Success(CoroutineSuspended()) => ()
      case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))
    continuation.future
