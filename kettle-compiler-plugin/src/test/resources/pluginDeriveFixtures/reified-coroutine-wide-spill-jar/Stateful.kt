package kettle.sample.corowide

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))

suspend inline fun <reified T> probe(x: Any?, base: Long, scale: Double): String {
    val doubled = base * 2L
    val scaled = scale * 1.5
    val settled = settle(1)
    val sum = doubled + base
    return (x is T).toString() + ":" + doubled + ":" + scaled + ":" + sum + ":" + scale + ":" + settled
}
