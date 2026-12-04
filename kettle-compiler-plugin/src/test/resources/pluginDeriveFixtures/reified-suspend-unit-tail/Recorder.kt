package kettle.sample.unittail

import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private val entries = CopyOnWriteArrayList<String>()

@Volatile
private var pending: Pair<String, Continuation<Unit>>? = null

suspend fun record(label: String): Unit = suspendCoroutine { continuation -> pending = label to continuation }

suspend inline fun <reified T> recordKind(x: Any?) = record((x is T).toString())

fun release() {
    val (label, continuation) = checkNotNull(pending) { "nothing is waiting" }
    pending = null
    entries.add(label)
    continuation.resume(Unit)
}

fun recorded(): String = entries.joinToString(",")
