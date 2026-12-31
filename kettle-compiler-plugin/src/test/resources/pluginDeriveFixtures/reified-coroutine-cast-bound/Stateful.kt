package kettle.sample.corocastbound

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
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

private fun <R> direct(releases: List<Int>, block: suspend () -> R): Result<R> {
    var outcome: Result<R>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    for (value in releases) release(value)
    return checkNotNull(outcome) { "the coroutine did not finish" }
}

suspend fun fetch(): Any? = park()

suspend inline fun <reified T : Number> bounded(label: String): String {
    val first = fetch() as T
    val second = fetch() as T
    return label + ":" + first.toInt() + ":" + second.toInt()
}

fun kotlinDirect(): String = direct(listOf(5, 6)) { bounded<Int>("a") }.getOrThrow()
