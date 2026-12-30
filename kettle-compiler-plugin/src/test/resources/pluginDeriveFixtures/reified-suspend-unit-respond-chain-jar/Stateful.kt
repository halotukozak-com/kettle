package kettle.sample.respond

import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.typeOf

@Volatile
private var pending: Continuation<Int>? = null

@Volatile
private var sent: String = ""

fun sentValue(): String = sent

suspend fun park(): Int = suspendCoroutine { continuation -> pending = continuation }

class Info(val kClass: KClass<*>, val nullable: Boolean, val type: KType?)

inline fun <reified T> info(): Info = Info(T::class, null is T, try { typeOf<T>() } catch (cause: Throwable) { null })

class Call {
    var status: String = ""

    suspend fun respond(message: Any?, info: Info) {
        sent = message.toString() + "/" + info.kClass.simpleName + "/" + status + "/" + park()
    }
}

suspend inline fun <reified T> Call.respondNullable(message: T) {
    respond(message, info<T>())
}

suspend inline fun <reified T : Any> Call.respond(message: T) {
    respondNullable(message)
}

suspend inline fun <reified T : Any> Call.respondWithType(status: String, message: T) {
    this.status = status
    respond(message)
}

fun release(value: Int) {
    val continuation = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    continuation.resume(value)
}
