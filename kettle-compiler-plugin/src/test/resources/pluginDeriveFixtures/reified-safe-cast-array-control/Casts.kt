package kettle.sample

inline fun <reified T> arrayOrNull(value: Any?): Array<T>? = value as? Array<T>

fun kotlinDirect(): String =
    listOf(
        arrayOrNull<String>(arrayOf("a"))?.size,
        arrayOrNull<Any>(arrayOf<Any>(1, 2))?.size,
        arrayOrNull<String>("a")?.size,
        arrayOrNull<String>(listOf("a"))?.size,
    ).joinToString(",")
