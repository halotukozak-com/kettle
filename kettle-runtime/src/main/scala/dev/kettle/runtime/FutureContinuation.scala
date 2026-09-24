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
        case value => complete(Success(value.asInstanceOf[T]))

    // Kotlin does not enforce single resumption. The first outcome wins; any later one is logged as a warning
    // and dropped, never thrown back into whichever thread delivered it.
    private def complete(outcome: Try[T]): Unit =
        if !promise.tryComplete(outcome) then
            FutureContinuation.log.warning(s"continuation already completed; ignoring second outcome $outcome")

object FutureContinuation:
    private val log = Logger.getLogger(classOf[FutureContinuation[?]].getName)

    // Runs a raw CPS call. A returned value or a synchronous throw completes the future immediately; the
    // COROUTINE_SUSPENDED sentinel leaves completion to a later resumeWith.
    def callSuspend[T](call: Continuation[T] => T | CoroutineSuspended): Future[T] =
        val continuation = FutureContinuation[T]()
        Try(call(continuation)) match
            case Success(CoroutineSuspended()) => ()
            case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))
        continuation.future
