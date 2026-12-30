package kettle.sample.hosted

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

class Registry(val name: String) {
    companion object {
        val prefix: String = "reg"

        suspend fun settle(n: Int): Int = park() + n

        suspend inline fun <reified T> probe(x: Any?, n: Int): String {
            val first = settle(n)
            val second = settle(first)
            return prefix + ":" + (x is T) + ":" + first + ":" + second
        }
    }
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
