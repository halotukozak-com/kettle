package kettle.sample.funvalue

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

fun parking(): suspend (Int) -> Int = { n -> park() + n }

suspend inline fun <reified T> probe(x: Any?, n: Int, noinline block: suspend (Int) -> Int): String {
    val first = block(n)
    val second = block(first)
    return (x is T).toString() + ":" + first + ":" + second
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
