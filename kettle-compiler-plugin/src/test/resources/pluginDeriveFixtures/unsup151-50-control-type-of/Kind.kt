package kettle.sample

import kotlin.reflect.typeOf

inline fun <reified T> typeName(): String = typeOf<T>().toString()

fun greet(name: String): String = "hello " + name
