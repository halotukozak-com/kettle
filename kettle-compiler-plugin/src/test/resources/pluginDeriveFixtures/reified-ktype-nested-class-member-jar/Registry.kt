package kettle.sample

import kotlin.reflect.KClass
import kotlin.reflect.typeOf

class Registry {
    class Builder {
        private val entries = mutableListOf<String>()

        fun extension(name: String, value: Any?): Builder {
            entries += "$name=$value"
            return this
        }

        inline fun <reified T> extension(value: T): Builder =
            extension((typeOf<T>().classifier as KClass<*>).simpleName!!, value)

        inline fun <reified T> countOf(values: List<Any?>): Int = values.count { it is T }

        fun build(): String = entries.joinToString(",")
    }
}

fun kotlinDirect(): String {
    val builder = Registry.Builder()
    builder.extension("plain", 1).extension("s").extension(2L)
    return builder.build() + "|" + builder.countOf<String>(listOf("a", 1, "b"))
}
