package kettle.sample.corotry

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

@PublishedApi
internal var finished: Int = 0

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    var result = "none"
    try {
        val settled = settle(n)
        result = (x is T).toString() + ":" + settled
    } catch (e: IllegalStateException) {
        result = "failed:" + e.message + ":" + (x is T)
    } finally {
        finished += 1
    }
    return result + ":finished=" + finished
}
