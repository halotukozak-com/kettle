package kettle.sample.caster

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import java.util.concurrent.CompletableFuture
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

suspend fun produce(kind: String): Any? = when (kind) {
    "sync" -> "text"
    "wrong" -> 42
    "null" -> null
    "int" -> 7
    "throw" -> throw IllegalStateException("boom")
    else -> suspendCoroutine { continuation ->
        Thread {
            when (kind) {
                "async" -> continuation.resume("text")
                "asyncWrong" -> continuation.resume(42)
                "asyncNull" -> continuation.resume(null)
                "asyncInt" -> continuation.resume(7)
                else -> continuation.resumeWithException(IllegalStateException("boom"))
            }
        }.start()
    }
}

suspend inline fun <reified T> fetch(kind: String): T = produce(kind) as T

suspend inline fun <reified T> fetchOrNull(kind: String): T? = produce(kind) as T?

private fun <R> outcomeOf(block: suspend () -> R): String {
    val outcome = CompletableFuture<String>()
    block.startCoroutine(
        Continuation(EmptyCoroutineContext) { result ->
            outcome.complete(result.fold({ "ok:$it" }, { "ex:${it.javaClass.simpleName}" }))
        },
    )
    return outcome.get()
}

fun expectedString(kind: String): String = outcomeOf { fetch<String>(kind) }

fun expectedNullable(kind: String): String = outcomeOf { fetchOrNull<String>(kind) }

fun expectedInt(kind: String): String = outcomeOf { fetch<Int>(kind) }
