package kettle.sample.statement

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

class Response(val payload: String)

suspend fun load(payload: String): String = payload + park()

suspend inline fun <reified T> Response.read(): T = load(payload) as T

suspend fun <R> runIn(context: String, block: suspend () -> R): R = block()

fun appending(): suspend (String) -> String = { value -> value + park() }

class Statement(@PublishedApi internal val useEngineDispatcher: Boolean) {
    var completed: Int = 0
        private set

    suspend fun fetch(): Response = Response("r" + park())

    fun complete() {
        completed += 1
    }

    suspend inline fun <reified T> body(noinline block: suspend (T) -> String): String {
        val response = fetch()
        try {
            val result = if (useEngineDispatcher) {
                runIn("engine") {
                    val value = response.read<T>()
                    block(value)
                }
            } else {
                val value = response.read<T>()
                block(value)
            }
            return result
        } finally {
            complete()
        }
    }
}

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))
