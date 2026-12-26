package kettle.sample.arrayclass

import kotlin.reflect.KClass

fun <T : Any> blankOf(type: KClass<T>): T =
    type.java.cast(java.lang.reflect.Array.newInstance(type.java.componentType, 1))

@PublishedApi
internal inline fun <reified T : Any> blank(): T = blankOf(T::class)

inline fun <reified T> arrayOrBlank(value: Array<T>?): Array<T> = value ?: blank()

fun describe(array: Array<*>): String = array.javaClass.simpleName + ":" + array.size

fun kotlinDirect(): String = describe(arrayOrBlank<String>(null)) + "," + describe(arrayOrBlank<Int>(null))
