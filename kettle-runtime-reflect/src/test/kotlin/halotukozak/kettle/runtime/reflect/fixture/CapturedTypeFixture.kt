package halotukozak.kettle.runtime.reflect.fixture

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

/** Shaped as the `TypeReference` of a library that reads `T` back from the generic superclass of a subclass. */
abstract class Reference<T> {
    val type: Type get() = (javaClass.genericSuperclass as ParameterizedType).actualTypeArguments[0]
}

private inline fun <reified T> captured(): String = object : Reference<T>() {}.type.toString()

/** What kotlinc writes into the captured class for each type. */
fun capturedRows(): Map<String, String> = mapOf(
    "Int" to captured<Int>(),
    "Int?" to captured<Int?>(),
    "String" to captured<String>(),
    "IntArray" to captured<IntArray>(),
    "Array<Int>" to captured<Array<Int>>(),
    "Array<String>" to captured<Array<String>>(),
    "Array<IntArray>" to captured<Array<IntArray>>(),
    "Array<List<Int>>" to captured<Array<List<Int>>>(),
    "(Int) -> Int" to captured<(Int) -> Int>(),
    "(String) -> Unit" to captured<(String) -> Unit>(),
    "List<Int>" to captured<List<Int>>(),
    "List<*>" to captured<List<*>>(),
    "List<Number>" to captured<List<Number>>(),
    "MutableList<Int>" to captured<MutableList<Int>>(),
    "MutableList<out Number>" to captured<MutableList<out Number>>(),
    "MutableList<in Int>" to captured<MutableList<in Int>>(),
    "MutableList<*>" to captured<MutableList<*>>(),
    "Map<String, Int>" to captured<Map<String, Int>>(),
)
