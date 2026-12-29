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

fun mapped(n: Int, d: Int = 1, block: (Int) -> String): String = block(n + d)

fun anything(n: Int, d: Int = 1, block: (Int) -> Any): String = block(n + d).toString()

fun takesAny(block: (Any) -> Unit): Unit = block("seen")

fun later(x: Int, d: Int = 10, block: suspend (Int) -> Any): String = blocking { block(x).toString() + d }

fun laterInt(x: Int, d: Int = 10, block: suspend (Int) -> Int): Int = blocking { block(x) + d }
