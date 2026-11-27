package kettle.sample.responder

import java.util.concurrent.CompletableFuture
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KType
import kotlin.reflect.typeOf

suspend fun respond(label: String, type: KType): String = suspendCoroutine { continuation ->
    Thread { continuation.resume("$label@$type") }.start()
}

suspend inline fun <reified T : Any> respondOr(value: Any?, label: String): String {
    val type = typeOf<T>()
    return if (value is T) respond("ok:$label", type) else respond("other:$label", type)
}

private fun runNow(block: suspend () -> String): String {
    val outcome = CompletableFuture<String>()
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result -> result.fold(outcome::complete, outcome::completeExceptionally) })
    return outcome.get()
}

fun expectedString(value: Any?): String = runNow { respondOr<String>(value, "s") }

fun expectedInt(value: Any?): String = runNow { respondOr<Int>(value, "i") }
