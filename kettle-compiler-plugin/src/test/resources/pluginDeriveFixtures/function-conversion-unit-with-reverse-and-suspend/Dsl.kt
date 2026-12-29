package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

private fun <T> blocking(body: suspend () -> T): T {
    var outcome: Result<T>? = null
    body.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    return checkNotNull(outcome) { "the coroutine did not complete" }.getOrThrow()
}

fun each(n: Int, d: Int = 1, block: (Int) -> Unit) {
    for (i in 1..n) block(i * d)
}

fun run2(x: Int, d: Int = 10, block: suspend (Int) -> Int): Int = blocking { block(x) + d }

fun sinkFor(label: String): (Int) -> Unit = { total += it }

private var total = 0

fun seen(): Int = total

fun twice(): (Int) -> Int = { it * 2 }
