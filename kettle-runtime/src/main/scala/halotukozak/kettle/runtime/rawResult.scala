package halotukozak.kettle.runtime

import kotlin.`Result$Failure` as KResultFailure

// Where Kotlin passes a `Result` as a plain `Object` (a parameter of a Scala implementation of an abstract member), the
// value is the bare success value or a `kotlin.Result$Failure`, neither of which is a `kotlin.Result` to the JVM, so a
// cast fails. This boxes it. A value that already is a `kotlin.Result` object is not raw and must not be passed here.
def boxResult[T](raw: Object): kotlin.Result[T] = raw match
  case failure: KResultFailure => kotlin.Result.failure(failure.exception)
  case value => kotlin.Result.success(value.asInstanceOf[T])
