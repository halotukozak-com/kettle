package kettle.sample.nullloop

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

fun mayThrow(value: String?) {
    throw IllegalStateException(value)
}

suspend inline fun <reified T> loopCarried(x: Any?): String {
    var last: String? = null
    var i = 0
    val seen = StringBuilder()
    while (i < 2) {
        val next = park().toString()
        seen.append(last).append(",")
        last = next
        i++
    }
    return seen.toString() + (x is T)
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
