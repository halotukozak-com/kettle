package kettle.sample

fun interface Sink {
    fun take(result: Result<Int>)
}

fun feed(sink: Sink) {
    sink.take(Result.success(1))
    sink.take(Result.failure(IllegalStateException("boom")))
}
