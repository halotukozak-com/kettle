package dev.kettle.coroutines

import dev.kettle.runtime.{Continuation, CoroutineSuspended}
import kotlin.coroutines.CoroutineContext

import scala.util.{Failure, Success, Try}

// Runs one suspending call, then `andThen` on its result. The call gets its own continuation: handing it the
// enclosing one would complete the block with the call's result instead of the block's.
def suspendThen[A, T](call: Continuation[A] ?=> Any)(andThen: A => Continuation[T] ?=> T | CoroutineSuspended)(
    using outer: Continuation[T],
): T | CoroutineSuspended =
  val step = new kotlin.coroutines.Continuation[A]:
    override def getContext: CoroutineContext = outer.getContext
    override def resumeWith(result: Any): Unit = result match
      case failure: kotlin.Result.Failure => outer.resumeWith(failure)
      case value => Try(andThen(fromKotlin(value))(using outer)) match
          case Success(CoroutineSuspended()) => ()
          case Success(next) => outer.resumeWith(next)
          case Failure(e) => outer.resumeWith(kotlin.ResultKt.createFailure(e))
  call(using step) match
    case CoroutineSuspended() => CoroutineSuspended.instance
    case value => andThen(fromKotlin(value))(using outer)

private def fromKotlin[A](value: Any): A =
  (if value.asInstanceOf[AnyRef] eq kotlin.Unit.INSTANCE then () else value).asInstanceOf[A]
