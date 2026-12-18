package kettle.sample.describer

import java.util.concurrent.CompletableFuture
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Shape(val type: KClass<*>, val reified: KType) {
    override fun toString(): String = "${type.simpleName}/$reified"
}

suspend fun lookup(label: String): String = suspendCoroutine { continuation ->
    Thread { continuation.resume("<$label>") }.start()
}

suspend inline fun describe(label: String, suffix: String, shape: Shape): String {
    val first = lookup(label + suffix)
    return try {
        lookup("$first:$shape")
    } catch (e: IllegalStateException) {
        "failed:${e.message}"
    }
}

suspend inline fun <reified R : Any> describe(label: String, suffix: String): String = describe(suffix, label, Shape(R::class, typeOf<R>()))

private fun runNow(block: suspend () -> String): String {
    val outcome = CompletableFuture<String>()
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result -> result.fold(outcome::complete, outcome::completeExceptionally) })
    return outcome.get()
}

fun expectedString(label: String, suffix: String): String = runNow { describe<String>(label, suffix) }

fun expectedInt(label: String, suffix: String): String = runNow { describe<Int>(label, suffix) }
