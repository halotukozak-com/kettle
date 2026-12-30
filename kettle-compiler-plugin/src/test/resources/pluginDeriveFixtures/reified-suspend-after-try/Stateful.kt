package kettle.sample.aftertry

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

suspend inline fun <reified T> afterTry(x: Any?, n: Int): String {
    val first = try {
        settle(n)
    } catch (e: IllegalStateException) {
        -1
    }
    val second = settle(first)
    return (x is T).toString() + ":" + first + ":" + second
}

suspend inline fun <reified T> inHandler(x: Any?, n: Int): String {
    val first = try {
        settle(n)
    } catch (e: IllegalStateException) {
        settle(n * 100)
    }
    return (x is T).toString() + ":" + n + ":" + first
}

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))
