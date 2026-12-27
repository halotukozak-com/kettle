package kettle.sample

import kotlin.reflect.KClass
import kotlin.reflect.typeOf

object Codec {
    fun encode(serializer: String, value: Any?): String = "$serializer:$value"

    inline fun <reified T> encode(value: T): String = encode((typeOf<T>().classifier as KClass<*>).simpleName!!, value)
}

class Host {
    companion object {
        fun kind(name: String, value: Any?): String = "$name/$value"

        inline fun <reified T> kind(value: T): String = kind((typeOf<T>().classifier as KClass<*>).simpleName!!, value)
    }
}

inline fun <reified T> describe(value: T): String = describe((typeOf<T>().classifier as KClass<*>).simpleName!!, value)

fun describe(name: String, value: Any?): String = "$name=$value"

fun kotlinDirect(): String = Codec.encode("s") + "|" + Host.kind(2L) + "|" + describe(3)
