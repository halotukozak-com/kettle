package kettle.sample.coroanon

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

suspend inline fun <reified T> viaObject(x: Any?): String {
    val settled = settle(1)
    val probe = object {
        fun test(): Boolean = x is T
    }
    val again = settle(2)
    return probe.test().toString() + ":" + settled + ":" + again
}

fun kotlinDirect(): String = listOf(
    direct(listOf(10, 20)) { viaObject<String>("a") }.getOrThrow(),
    direct(listOf(30, 40)) { viaObject<String>(3) }.getOrThrow(),
).joinToString("|")
