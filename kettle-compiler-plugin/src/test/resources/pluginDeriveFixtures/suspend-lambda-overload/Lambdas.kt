package kettle.sample

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

private fun <T> blocking(body: suspend () -> T): T {
    var outcome: Result<T>? = null
    body.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    return checkNotNull(outcome) { "the coroutine did not complete" }.getOrThrow()
}

fun applyTwice(x: Int, block: suspend (Int) -> Int): Int = blocking { block(block(x)) }

fun Int.mapWith(block: suspend (Int) -> Int): Int = blocking { block(this@mapWith) }

suspend fun plusOne(x: Int): Int = x + 1

object Tools {
    fun triple(x: Int, block: suspend (Int) -> Int): Int = blocking { block(x) * 3 }
}

class Runner(private val base: Int) {
    fun run(block: suspend (Int) -> Int): Int = blocking { block(base) }
}
