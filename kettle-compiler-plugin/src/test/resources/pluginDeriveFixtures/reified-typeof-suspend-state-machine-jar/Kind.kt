package kettle.sample.typeofstate

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.typeOf

@Volatile
private var pending: Continuation<Int>? = null

suspend fun settle(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend inline fun <reified T> typeName(prefix: String, wide: Long): String {
    val settled = settle()
    return prefix + typeOf<T>().toString() + settled + wide
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
