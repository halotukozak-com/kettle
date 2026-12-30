package kettle.sample.hosted

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun settle(n: Int): Int = park() + n

class Registry(val prefix: String) {
    @PublishedApi
    internal var settled: Int = 0

    suspend inline fun <reified T> probe(x: Any?, n: Int): String {
        val first = settle(n)
        settled += 1
        val second = settle(first)
        settled += 1
        return prefix + ":" + (x is T) + ":" + first + ":" + second + ":" + settled
    }
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
