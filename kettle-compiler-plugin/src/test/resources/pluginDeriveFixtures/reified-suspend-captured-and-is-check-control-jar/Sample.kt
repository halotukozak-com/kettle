package kettle.sample.capturedis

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

abstract class Ref<T> {
    fun argument(): String = (javaClass.genericSuperclass as java.lang.reflect.ParameterizedType).actualTypeArguments[0].typeName
}

suspend inline fun <reified T : Any> argumentAndCheck(x: Any?): String {
    val ref = object : Ref<T>() {}
    val waited = park()
    return ref.argument() + ":" + (x is T) + ":" + waited
}
