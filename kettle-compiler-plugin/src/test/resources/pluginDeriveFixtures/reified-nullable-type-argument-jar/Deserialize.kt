package kettle.sample.sse

import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.typeOf

class TypeInfo(val type: KClass<*>, val reifiedType: KType?)

inline fun <reified T> typeInfo(): TypeInfo = TypeInfo(T::class, typeOf<T>())

class Session(val deserializer: (TypeInfo, String) -> Any?)

class Event<D>(val data: D?)

inline fun <reified T> Session.deserialize(data: String?): T? = data?.let {
    deserializer(typeInfo<T>(), data) as? T
}

inline fun <reified T> Session.deserialize(event: Event<String>): T? = deserialize(event.data)

fun echo(): Session = Session { info, data -> if (info.type == Int::class) data.length else data }

fun kotlinDirect(): String {
    val session = echo()
    return session.deserialize<String>(Event("abc")).toString() + "," +
        session.deserialize<Int>(Event("abc")).toString() + "," +
        session.deserialize<Int>(Event<String>(null)).toString()
}
