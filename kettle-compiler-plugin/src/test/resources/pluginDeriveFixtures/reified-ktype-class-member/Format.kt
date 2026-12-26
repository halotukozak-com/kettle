package kettle.sample

import kotlin.reflect.KClass
import kotlin.reflect.typeOf

class Format {
    fun encode(serializer: String, value: Any?): String = "$serializer:$value"

    inline fun <reified T> encode(value: T): String = encode((typeOf<T>().classifier as KClass<*>).simpleName!!, value)

    inline fun <reified T> kindOf(value: T): String = (typeOf<T>().classifier as? KClass<*>)?.simpleName ?: "?"
}

fun kotlinDirect(): String {
    val format = Format()
    return format.encode("plain", 1) + "|" + format.encode("s") + "|" + format.kindOf(1L)
}
