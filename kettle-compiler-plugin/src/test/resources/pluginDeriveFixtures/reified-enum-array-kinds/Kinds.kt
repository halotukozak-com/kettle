package kettle.sample

import java.util.concurrent.TimeUnit

inline fun <reified T : Enum<T>> enumNames(): List<String> = enumValues<T>().map { it.name }

inline fun <reified T : Enum<T>> parseEnum(name: String): T = enumValueOf<T>(name)

inline fun <reified T> nulls(size: Int): Array<T?> = arrayOfNulls<T>(size)

inline fun <reified T> pairOf(first: T, second: T): Array<T> = arrayOf(first, second)

inline fun <reified T> toArray(items: List<T>): Array<T> = items.toTypedArray()

fun kotlinDirect(): String =
    listOf(
        enumNames<TimeUnit>().toString(),
        parseEnum<TimeUnit>("SECONDS").toString(),
        nulls<String>(2).let { it.javaClass.simpleName + it.contentToString() },
        pairOf("a", "b").let { it.javaClass.simpleName + it.contentToString() },
        toArray(listOf(1, 2, 3)).let { it.javaClass.simpleName + it.contentToString() },
    ).joinToString("|")
