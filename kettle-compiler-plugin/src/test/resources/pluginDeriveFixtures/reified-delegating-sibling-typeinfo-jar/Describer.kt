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

class Info(val type: KClass<*>, val isNullable: Boolean, val kotlinType: KType?) {
    override fun toString(): String = "${type.simpleName}/$isNullable/$kotlinType"
}

inline fun <reified T> infoOf(): Info {
    val kotlinType = try {
        typeOf<T>()
    } catch (_: Throwable) {
        null
    }
    return Info(T::class, null is T, kotlinType)
}

private var lastReport: String = ""

fun lastReport(): String = lastReport

fun record(text: String) {
    lastReport = text
}

suspend fun lookup(label: String): String = suspendCoroutine { continuation ->
    Thread { continuation.resume("<$label>") }.start()
}

suspend inline fun <R> report(label: String, info: Info, value: R, code: Int?) {
    val first = lookup(label)
    try {
        record("$first:$info:$value:$code:" + lookup("again"))
    } catch (e: IllegalStateException) {
        record("failed:${e.message}")
    }
}

suspend inline fun <reified R> report(label: String, value: R, code: Int? = null): Unit =
    report(label, infoOf<R>(), value, code)

private fun runNow(block: suspend () -> Unit): String {
    val outcome = CompletableFuture<Unit>()
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result -> result.fold(outcome::complete, outcome::completeExceptionally) })
    outcome.get()
    return lastReport
}

fun expectedString(label: String, value: String): String = runNow { report<String>(label, value) }

fun expectedCoded(label: String, value: Int, code: Int): String = runNow { report<Int>(label, value, code) }
