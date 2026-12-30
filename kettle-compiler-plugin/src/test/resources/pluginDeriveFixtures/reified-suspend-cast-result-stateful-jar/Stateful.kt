package kettle.sample.castresult

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

private val waiting = LinkedBlockingQueue<Continuation<Any?>>()

suspend fun fetch(): Any? = suspendCoroutine { continuation -> waiting.put(continuation) }

suspend inline fun <reified T> probe(label: String): String {
    val first = fetch() as T
    val second = fetch() as T
    return label + ":" + first + ":" + second
}

fun release(value: Any?) {
    val continuation = checkNotNull(waiting.poll(10, TimeUnit.SECONDS)) { "nothing is waiting" }
    continuation.resume(value)
}
