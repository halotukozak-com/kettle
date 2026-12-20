package halotukozak.kettle.runtime.fixture

/** Declared with `Any`, so kotlinc boxes the value. */
fun boxedSuccess(value: Int): Any = Result.success(value)

fun boxedFailure(exception: Throwable): Any = Result.failure<Int>(exception)

fun interface ResultSink {
    fun accept(result: Result<Int>)
}

fun interface ResultDescriber {
    fun describe(result: Result<Int>): String
}

fun deliver(
    value: Int,
    exception: Throwable?,
    sink: ResultSink,
) {
    sink.accept(if (exception == null) Result.success(value) else Result.failure(exception))
}

val describer: ResultDescriber = ResultDescriber { result ->
    result.fold({ "Success($it)" }, { "Failure($it)" })
}
