package kettle.sample.trytail

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun parkText(): String = park().toString()

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))

suspend inline fun <reified T : Any> guarded(x: Any?): String {
    try {
        return parkText()
    } catch (e: IllegalStateException) {
        return "failed:" + e.message + ":" + (x is T)
    }
}
