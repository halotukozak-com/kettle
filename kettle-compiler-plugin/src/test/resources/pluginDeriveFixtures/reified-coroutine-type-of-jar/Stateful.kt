package kettle.sample.corotypeof

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KType
import kotlin.reflect.typeOf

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

class Info(val type: KType, val nullable: KType, val admitsNull: Boolean, val settled: Int)

suspend inline fun <reified T> describeType(): Info {
    val settled = settle(1)
    return Info(typeOf<T>(), typeOf<T?>(), null is T, settled)
}

fun same(actual: Info, expected: Info): String =
    "${actual.type == expected.type}:${actual.type.hashCode() == expected.type.hashCode()}:" +
        "${actual.nullable == expected.nullable}:${actual.admitsNull}:${expected.admitsNull}:${actual.settled}"

fun kotlinString(): Info = direct(listOf(10)) { describeType<String>() }.getOrThrow()

fun kotlinList(): Info = direct(listOf(20)) { describeType<List<String>>() }.getOrThrow()

fun kotlinInt(): Info = direct(listOf(30)) { describeType<Int>() }.getOrThrow()
