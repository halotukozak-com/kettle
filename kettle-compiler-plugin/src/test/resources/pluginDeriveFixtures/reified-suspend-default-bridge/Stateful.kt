package kettle.sample.defaulted

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

suspend inline fun <reified T> probe(x: Any?, n: Int, extra: Int = 5, label: String = "p", note: String? = null): String = try {
    val first = settle(n)
    val second = settle(first + extra)
    label + ":" + note + ":" + (x is T).toString() + ":" + first + ":" + second
} catch (e: IllegalStateException) {
    label + ":" + note + ":failed:" + e.message
}

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))
