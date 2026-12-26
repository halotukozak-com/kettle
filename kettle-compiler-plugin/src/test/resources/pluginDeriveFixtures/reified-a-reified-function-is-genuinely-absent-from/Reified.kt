package kettle.sample

import kotlin.reflect.typeOf

inline fun <reified T> isInstanceOfT(x: Any?): Boolean = x is T

inline fun <reified T> typeNameOfT(): String = typeOf<T>().toString()

interface Check {
    fun test(value: Any?): Boolean
}

inline fun <reified T> classNameOfT(): Check = object : Check {
    override fun test(value: Any?): Boolean = value is T && typeOf<T>().isMarkedNullable
}

fun greet(name: String): String = "hello " + name
