package kettle.sample.pairing

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    val pair = Pair("k", settle(n))
    val text = StringBuilder().append("b").append(settle(pair.second)).toString()
    return (x is T).toString() + ":" + pair + ":" + text
}
