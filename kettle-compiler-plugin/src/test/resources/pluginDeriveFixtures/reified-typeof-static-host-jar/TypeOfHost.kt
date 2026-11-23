package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User(val name: String)

class Described(val label: String, val kType: KType?)

inline fun <reified T> typeOfOrNull(): KType? =
    try {
        typeOf<T>()
    } catch (_: Throwable) {
        null
    }

inline fun <reified T> describe(statusCode: Int, big: Long, value: T): Described =
    Described("$statusCode:$big:${T::class.simpleName}:${value is T}", typeOfOrNull<T>())

fun expectedList(): Described = describe<List<User>>(200, 1L, emptyList())

fun expectedInt(): Described = describe<Int>(1, 2L, 7)

fun expectedMap(): Described = describe<Map<String, List<Int>>>(3, 4L, emptyMap())
