package kettle.sample.stateful

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = if (n <= 0) park() else settle(n - 1) + 1

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    val settled = settle(n)
    return (x is T).toString() + ":" + n + ":" + settled
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
