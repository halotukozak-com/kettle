package kettle.sample.defaulted

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

suspend inline fun <reified T> probe(x: Any?, n: Int, extra: Int = 5): String {
    val first = settle(n)
    val second = settle(first + extra)
    return (x is T).toString() + ":" + n + ":" + first + ":" + second
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
