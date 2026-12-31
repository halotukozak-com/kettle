package kettle.sample.coroenum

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

suspend inline fun <reified T : Enum<T>> names(): String {
    val settled = settle(1)
    return enumValues<T>().joinToString(",") + ":" + settled
}

suspend inline fun <reified T : Enum<T>> byName(name: String): String {
    val settled = settle(1)
    return enumValueOf<T>(name).toString() + ":" + settled
}

fun kotlinNames(): String = direct(listOf(10)) { names<java.time.DayOfWeek>() }

fun kotlinByName(name: String): String = direct(listOf(10)) { byName<java.time.DayOfWeek>(name) }
