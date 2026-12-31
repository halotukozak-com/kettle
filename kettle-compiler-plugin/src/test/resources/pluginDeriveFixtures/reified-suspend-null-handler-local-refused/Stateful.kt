package kettle.sample.nullhandler

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

fun mayThrow(value: String?) {
    throw IllegalStateException(value)
}

suspend inline fun <reified T> handlerLocal(x: Any?): String {
    var saved: String? = null
    try {
        saved = park().toString()
        mayThrow(saved)
    } catch (e: IllegalStateException) {
        val value = park().toString()
        return saved + value + (x is T)
    }
    return saved + (x is T)
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
