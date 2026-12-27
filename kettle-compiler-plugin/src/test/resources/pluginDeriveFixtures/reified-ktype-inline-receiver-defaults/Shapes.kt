package kettle.sample

import kotlin.reflect.KClass
import kotlin.reflect.typeOf

fun name(value: Any?): String = (value as? Any)?.let { it::class.simpleName } ?: "null"

inline fun <reified T> String.tag(value: T, suffix: String = "!"): String =
    this + ":" + (typeOf<T>().classifier as KClass<*>).simpleName + ":" + value + suffix

class Scope(val prefix: String) {
    inline fun <reified T> label(value: T, count: Int = 1): String =
        prefix + (typeOf<T>().classifier as KClass<*>).simpleName + value + count
}

fun kotlinDirect(): String = "a".tag(1) + "|" + "b".tag("x", "?") + "|" + Scope("p").label(2L) + "|" + Scope("q").label(3, 4)
