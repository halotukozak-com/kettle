package kettle.sample.typeofarg

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KType
import kotlin.reflect.typeOf

@Volatile
private var pending: Continuation<Int>? = null

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

suspend fun respond(label: String, type: KType): String = "$label@$type#" + park()

suspend inline fun <reified T : Any> guarded(label: String): String = try {
    respond(label, typeOf<T>())
} catch (e: IllegalStateException) {
    "failed:${e.message}"
}

private fun takePending(): Continuation<Int> {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    return continuation
}

fun release(value: Int) = takePending().resume(value)

fun fail(message: String) = takePending().resumeWithException(IllegalStateException(message))
