package kettle.sample

interface Handler {
    fun handle(result: Result<Int>): String

    fun <T> pick(result: Result<T>, fallback: T): T

    fun Result<Int>.describe(): String

    fun run(value: Int): String = handle(Result.success(value)) + "," + Result.success(value).describe()
}

abstract class Listener {
    abstract fun listen(result: Result<List<String?>>): String
}

fun interface Sink {
    fun accept(result: Result<String>): String
}

class PlainHandler : Handler {
    override fun handle(result: Result<Int>): String = result.fold({ "ok $it" }, { "failed ${it.message}" })

    override fun <T> pick(result: Result<T>, fallback: T): T = result.getOrDefault(fallback)

    override fun Result<Int>.describe(): String = if (isSuccess) "success" else "failure"
}

fun deliver(sink: Sink, value: String): String = sink.accept(Result.success(value))

fun fail(sink: Sink, message: String): String = sink.accept(Result.failure(IllegalStateException(message)))

fun handleBoth(handler: Handler, message: String): String =
    handler.handle(Result.success(1)) + "," + handler.handle(Result.failure(IllegalStateException(message)))

fun listenTo(listener: Listener): String = listener.listen(Result.success(listOf("a", null)))

val echoSink: Sink = Sink { result -> result.fold({ it }, { "!" + it.message }) }
