package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class Sink {
    val seen = StringBuilder()
}

context(sink: Sink)
inline fun <reified T> recordClass(value: Any?): String {
    sink.seen.append("c")
    return T::class.simpleName + ":" + (value is T)
}

context(sink: Sink)
inline fun <reified T> recordType(value: T): KType? {
    sink.seen.append("t")
    return try {
        typeOf<T>()
    } catch (_: Throwable) {
        null
    }
}

fun expectedList(): KType = typeOf<List<String>>()
