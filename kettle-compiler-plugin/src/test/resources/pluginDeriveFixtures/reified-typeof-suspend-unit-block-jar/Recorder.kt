package kettle.sample.unitblock

import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Info(val type: KType)

inline fun <reified T> info(): Info = Info(typeOf<T>())

private val entries = CopyOnWriteArrayList<String>()

@Volatile
private var pending: Pair<String, Continuation<Unit>>? = null

suspend fun record(label: String, info: Info): Unit = suspendCoroutine { continuation ->
    pending = "$label@${(info.type.classifier as KClass<*>).java.name}" to continuation
}

suspend inline fun <reified T> recordTyped(label: String) {
    record(label, info<T>())
}

fun release() {
    val (label, continuation) = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    entries.add(label)
    continuation.resume(Unit)
}

fun recorded(): String = entries.joinToString(",")
