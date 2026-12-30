package kettle.sample.reflocal

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun tag(n: Int): String = "t" + n + park()

suspend fun echo(text: String): String = text + park()

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    val head = tag(n)
    val tail = echo(head)
    return (x is T).toString() + ":" + head + ":" + tail
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
