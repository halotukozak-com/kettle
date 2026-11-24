package kettle.sample

import kotlin.reflect.typeOf

inline fun <reified T> typeNameOf(value: T): String = typeOf<T>().toString()

inline fun <reified T> nameOf(value: T): String = typeNameOf(value)
