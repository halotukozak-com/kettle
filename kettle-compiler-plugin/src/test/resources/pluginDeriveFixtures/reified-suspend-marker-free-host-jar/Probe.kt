package kettle.sample.markerfree

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend inline fun <reified T : Any> probe(n: Int, label: String = T::class.java.simpleName): String = try {
    val settled = park()
    label + ":" + n + ":" + settled
} catch (e: IllegalStateException) {
    label + ":failed:" + e.message
}

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))
