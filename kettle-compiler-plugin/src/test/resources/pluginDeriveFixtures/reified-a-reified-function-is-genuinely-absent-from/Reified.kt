package kettle.sample

import kotlin.reflect.typeOf

inline fun <reified T> isInstanceOfT(x: Any?): Boolean = x is T

inline fun <reified T> classNameOfT(): String = typeOf<T>().toString()

fun greet(name: String): String = "hello " + name
