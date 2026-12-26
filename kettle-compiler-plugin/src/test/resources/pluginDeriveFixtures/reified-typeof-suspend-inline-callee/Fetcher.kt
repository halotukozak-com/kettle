package kettle.sample.fetcher

import java.util.concurrent.CompletableFuture
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Info(val type: KType)

inline fun <reified T> info(): Info = Info(typeOf<T>())

suspend fun fetch(info: Info): String = suspendCoroutine { continuation ->
    Thread { continuation.resume("fetched@${info.type}") }.start()
}

suspend inline fun <reified T> fetchTyped(): String = fetch(info<T>())

suspend inline fun <reified T> fetchNullable(): String? = fetchTyped<T>()

private fun runNow(block: suspend () -> String?): String? {
    val outcome = CompletableFuture<String?>()
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result -> result.fold(outcome::complete, outcome::completeExceptionally) })
    return outcome.get()
}

fun expectedString(): String? = runNow { fetchNullable<String>() }

fun expectedInt(): String? = runNow { fetchNullable<Int>() }
