package kettle.sample.loopy

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    var total = 0
    for (i in 0 until n) {
        val settled = settle(i)
        total += settled
    }
    return (x is T).toString() + ":" + total
}

suspend inline fun <reified T> until(x: Any?, limit: Int): String {
    var rounds = 0
    var last = 0
    while (last < limit) {
        last = settle(last)
        rounds++
    }
    return (x is T).toString() + ":" + rounds + ":" + last
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
