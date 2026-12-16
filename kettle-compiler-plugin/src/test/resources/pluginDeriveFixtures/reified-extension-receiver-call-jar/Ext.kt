package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

inline fun <reified R : Any> Int.check(value: Any): String = "${this + 1}:${value is R}"

fun <A> Int.pick(value: A, other: A): A = if (this > 0) value else other

inline fun <reified R : Any> String.has(): Boolean = (this as Any) is R

fun <A> Int.last(label: String, block: StringBuilder.() -> A): String =
    StringBuilder("$this$label:").apply { append(block()) }.toString()

fun <A> Int.viaSuspend(value: A, block: suspend (A) -> A): A {
    var outcome: Result<A>? = null
    suspend { block(value) }.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    return checkNotNull(outcome) { "the coroutine did not complete" }.getOrThrow()
}
