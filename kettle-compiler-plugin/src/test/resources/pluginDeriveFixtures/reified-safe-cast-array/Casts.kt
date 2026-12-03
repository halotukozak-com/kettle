package kettle.sample

inline fun <reified T> arrayOrNull(value: Any?): Array<T>? = value as? Array<T>

inline fun <reified T> arrayOutOrNull(value: Any?): Array<out T>? = value as? Array<out T>

inline fun <reified T> arrayOrThrow(value: Any?): Array<T> = value as Array<T>

inline fun <reified T> arrayClassName(): String = Array<T>::class.java.simpleName

fun kotlinDirect(): String =
    listOf(
        arrayOrNull<String>(arrayOf("a", "b"))?.size,
        arrayOrNull<Any>(arrayOf<Any>(1, 2, 3))?.size,
        arrayOrNull<String>("a")?.size,
        arrayOrNull<String>(listOf("a"))?.size,
        arrayOutOrNull<String>(arrayOf("a"))?.size,
        arrayOutOrNull<String>("a")?.size,
        arrayOrThrow<String>(arrayOf("a", "b")).size,
        arrayClassName<String>(),
    ).joinToString(",")
