package halotukozak.kettle.runtime

import kotlin.`Result$Failure` as KResultFailure

import scala.util.{Failure, Success, Try}

/**
 * The value Kotlin passes where it declares a `kotlin.Result<T>` parameter: a success is the bare `T`, a failure is
 * the internal `Result$Failure`. It erases to `Object`, as in Kotlin, so it can be passed back unchanged.
 *
 * The right-hand side is `Any` on purpose: a union of `T` with those classes erases to their common supertype,
 * `java.io.Serializable` for `T = String`, which no longer matches the compiled Kotlin method.
 */
opaque type Result[+T] = Any

object Result:
  def success[T](value: T): Result[T] = value

  def failure[T](exception: Throwable): Result[T] = new KResultFailure(exception)

  def fromTry[T](result: Try[T]): Result[T] = result match
    case Success(value) => success(value)
    case Failure(exception) => failure(exception)

  /** Unboxes a `kotlin.Result`: passed on as the box itself, Kotlin would read it as a successful value. */
  def wrap[T](result: kotlin.Result[T]): Result[T] = ResultUnboxing.unbox(result).asInstanceOf[Result[T]]

  /** The inverse of [[wrap]]: a `kotlin.Result` box around [result], for a Kotlin parameter declared as `Result<T>`. */
  def box[T](result: Result[T]): kotlin.Result[T] = ResultUnboxing.box(result).asInstanceOf[kotlin.Result[T]]

  extension [T](result: Result[T]) {
    def isFailure: Boolean = result.isInstanceOf[KResultFailure]

    def isSuccess: Boolean = !isFailure

    def exceptionOrNull: Throwable | Null = (result: Any) match
      case failed: KResultFailure => failed.exception
      case _ => null

    def getOrThrow: T = (result: Any) match
      case failed: KResultFailure => throw failed.exception
      case value => value.asInstanceOf[T]

    def toTry: Try[T] = (result: Any) match
      case failed: KResultFailure => Failure(failed.exception)
      case value => Success(value.asInstanceOf[T])

    def toEither: Either[Throwable, T] = (result: Any) match
      case failed: KResultFailure => Left(failed.exception)
      case value => Right(value.asInstanceOf[T])
  }
