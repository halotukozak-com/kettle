package kettle.sample.guarded

import kotlin.reflect.KType
import kotlin.reflect.typeOf

suspend fun respond(label: String, type: KType): String = "$label@$type"

suspend inline fun <reified T : Any> guarded(label: String): String = try {
    respond(label, typeOf<T>())
} catch (e: IllegalStateException) {
    "failed:${e.message}"
}
