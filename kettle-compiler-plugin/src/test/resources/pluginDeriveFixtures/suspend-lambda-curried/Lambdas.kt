package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

private fun <T> blocking(body: suspend () -> T): T {
    var outcome: Result<T>? = null
    body.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    return checkNotNull(outcome) { "the coroutine did not complete" }.getOrThrow()
}

fun run1(x: Int, block: suspend (Int) -> Int): Int = blocking { block(x) }

fun run2(x: Int, d: Int = 10, block: suspend (Int) -> Int): Int = blocking { block(x) + d }

fun tick(label: String, block: suspend () -> Unit): String = blocking {
    block()
    label
}
