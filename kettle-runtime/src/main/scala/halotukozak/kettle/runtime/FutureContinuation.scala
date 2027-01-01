package halotukozak.kettle.runtime

import kotlin.`Result$Failure` as KResultFailure
import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}

import java.util.logging.Logger
import scala.annotation.targetName
import scala.concurrent.{Future, Promise}
import scala.util.{Failure, Success, Try}

final class FutureContinuation[T](ctx: CoroutineContext = EmptyCoroutineContext) extends Continuation[T]:
  private val promise = Promise[T]()

  def future: Future[T] = promise.future

  @targetName("getContext")
  override val context: CoroutineContext = ctx

  // Real JVM param is raw Object: a success is the bare value itself, a failure is a kotlin.Result.Failure
  // wrapper -- Result<T> never actually boxes as a Result instance at this boundary.
  override def resumeWith(result: Object): Unit =
    result match
      case f: KResultFailure => complete(Failure(f.exception))
      case value => complete(Success(value.asInstanceOf[T]))

  private[runtime] def complete(outcome: Try[T]): Unit =
    val normalized = outcome match
      case Success(kotlin.Unit()) => Success(().asInstanceOf[T])
      case other => other
    if !promise.tryComplete(normalized) then
      FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome ${normalized.toString}")

object FutureContinuation:
  private val log = Logger.getLogger(classOf[FutureContinuation[?]].getName)

extension (companion: Future.type)
  def fromSuspend[T](call: Suspend[T])(using outer: CoroutineContext = EmptyCoroutineContext): Future[T] =
    val continuation: FutureContinuation[T] = FutureContinuation[T](outer)
    Try(call(using continuation)) match
      case Success(CoroutineSuspended()) => ()
      case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))
    continuation.future
