package kettle.sample.computed

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    val first = settle(n.toString().length + n)
    val label = "v=" + x + ":" + settle(first)
    return (x is T).toString() + ":" + first + ":" + label
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
