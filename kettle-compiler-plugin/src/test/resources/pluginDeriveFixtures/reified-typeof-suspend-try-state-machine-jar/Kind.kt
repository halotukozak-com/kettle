package kettle.sample.typeofguarded

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.typeOf

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend inline fun <reified T> typeName(prefix: String): String = try {
    val settled = park()
    prefix + typeOf<T>().toString() + settled
} catch (e: IllegalStateException) {
    prefix + typeOf<T>().toString() + "!" + e.message
}

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))
