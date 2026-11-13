package kettle.sample

import kotlin.reflect.typeOf

inline fun <reified T> nameOf(value: T): String = typeOf<T>().toString()
