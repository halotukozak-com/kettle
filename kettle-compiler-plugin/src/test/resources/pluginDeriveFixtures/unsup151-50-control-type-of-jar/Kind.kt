package kettle.sample

import kotlin.reflect.typeOf

inline fun <reified T> typeName(): String = typeOf<T>().toString()
