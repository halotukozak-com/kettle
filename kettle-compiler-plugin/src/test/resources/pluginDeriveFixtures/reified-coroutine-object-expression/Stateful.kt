package kettle.sample.coroobject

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

fun <R> direct(releases: List<Int>, block: suspend () -> R): R {
    var outcome: Result<R>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    for (value in releases) release(value)
    return checkNotNull(outcome) { "the coroutine did not finish" }.getOrThrow()
}

interface Tester {
    fun test(value: Any?): Boolean
}

suspend inline fun <reified T> probe(x: Any?): String {
    val settled = settle(1)
    val tester: Tester = object : Tester {
        override fun test(value: Any?) = value is T
    }
    return tester.test(x).toString() + ":" + settled
}

fun kotlinProbe(x: Any?): String = direct(listOf(10)) { probe<String>(x) }
