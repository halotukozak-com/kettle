package kettle.sample.tailmixed

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

@Volatile
private var drained: Int = 0

fun drainedValue(): Int = drained

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

suspend fun record(n: Int) {
    drained = park() + n
}

suspend inline fun <reified T> probe(x: Any?, n: Int): Int {
    val settled = settle(n)
    return if (x is T) settle(settled) else -1
}

suspend inline fun <reified T> drain(x: Any?, n: Int) {
    val settled = settle(n)
    if (x is T) record(settled)
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
