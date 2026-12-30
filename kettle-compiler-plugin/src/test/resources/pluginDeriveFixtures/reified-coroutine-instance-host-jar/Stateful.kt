package kettle.sample.corohost

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))

class Registry(val prefix: String) {
    @PublishedApi
    internal var settled: Int = 0

    suspend inline fun <reified T, reified R> probe(x: Any?, y: Any?, n: Int): String {
        val first = settle(n)
        settled += 1
        return prefix + ":" + (x is T) + ":" + (y is R) + ":" + first + ":" + settled
    }
}
