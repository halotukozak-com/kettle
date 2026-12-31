package kettle.sample.statement

import kotlin.coroutines.Continuation
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

class Response(val payload: String)

suspend fun load(payload: String): String = payload + park()

suspend inline fun <reified T> Response.read(): T = load(payload) as T

suspend fun <R> runIn(context: String, block: suspend () -> R): R = block()

fun appending(): suspend (String) -> String = { value -> value + park() }

@PublishedApi
internal inline fun <T> unwrapCancellation(block: () -> T): T {
    try {
        return block()
    } catch (cause: CancellationException) {
        throw IllegalStateException("unwrapped", cause)
    }
}

class Statement(@PublishedApi internal val useEngineDispatcher: Boolean) {
    var completed: Int = 0
        private set

    suspend fun fetch(): Response = Response("r" + park())

    @PublishedApi
    internal fun complete() {
        completed += 1
    }

    @PublishedApi
    internal suspend fun cleanup(response: Response, cause: Throwable?) {
        complete()
    }

    suspend inline fun <reified T> body(): T = unwrapCancellation {
        val response = fetch()
        try {
            response.read<T>()
        } finally {
            complete()
        }
    }

    suspend inline fun <reified T, R> body(crossinline block: suspend (T) -> R): R = unwrapCancellation {
        val response = fetch()
        var cause: Throwable? = null
        try {
            if (useEngineDispatcher) {
                runIn("engine") { block(response.read<T>()) }
            } else {
                block(response.read<T>())
            }
        } catch (failure: Throwable) {
            cause = failure
            throw failure
        } finally {
            cleanup(response, cause)
        }
    }
}

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)
