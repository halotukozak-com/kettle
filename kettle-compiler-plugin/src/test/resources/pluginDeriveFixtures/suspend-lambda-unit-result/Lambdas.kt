package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

private fun <T> blocking(body: suspend () -> T): T {
    var outcome: Result<T>? = null
    body.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    return checkNotNull(outcome) { "the coroutine did not complete" }.getOrThrow()
}

fun eachS(n: Int, d: Int = 1, block: suspend (Int) -> Unit): Int = blocking {
    for (i in 1..n) block(i * d)
    n
}

fun onceS(block: suspend () -> Unit): String = blocking {
    val first: Unit = block()
    "$first"
}

fun valueS(block: suspend () -> Int): Int = blocking { block() + 1 }
