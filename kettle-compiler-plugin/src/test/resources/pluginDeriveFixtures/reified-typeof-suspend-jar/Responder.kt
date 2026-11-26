package kettle.sample.responder

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.reflect.KType
import kotlin.reflect.typeOf

suspend fun respond(label: String, type: KType): String = "$label@$type"

suspend inline fun <reified T : Any> respondOr(value: Any?, label: String): String {
    val type = typeOf<T>()
    return if (value is T) respond("ok:$label", type) else respond("other:$label", type)
}

private fun runNow(block: suspend () -> String): String {
    var outcome: Result<String>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
    return outcome!!.getOrThrow()
}

fun expectedString(value: Any?): String = runNow { respondOr<String>(value, "s") }

fun expectedInt(value: Any?): String = runNow { respondOr<Int>(value, "i") }
