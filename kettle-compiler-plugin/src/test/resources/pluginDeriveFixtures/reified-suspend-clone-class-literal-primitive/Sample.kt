package kettle.sample.cloneliteral

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))

suspend inline fun <reified T : Any> sameLiteral(): Boolean {
    val own = T::class.java
    val inner = object { fun cls(): Class<*> = T::class.java }
    park()
    return own == inner.cls()
}
