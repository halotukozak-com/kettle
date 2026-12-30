package kettle.sample.dropped

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

@Volatile
private var recorded: Int = 0

fun recordedValue(): Int = recorded

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun record(n: Int) {
    recorded = park() + n
}

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    record(n)
    return (x is T).toString() + ":" + n + ":" + recordedValue()
}

suspend inline fun <reified T> relay(x: Any?, n: Int, noinline block: suspend (Int) -> Unit): String {
    block(n)
    return (x is T).toString() + ":" + n + ":" + recordedValue()
}

fun recording(): suspend (Int) -> Unit = { n -> record(n) }

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
