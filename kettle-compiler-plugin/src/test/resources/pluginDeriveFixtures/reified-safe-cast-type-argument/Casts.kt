package kettle.sample

class Box<T>(val value: T)

inline fun <reified T> listOrNull(value: Any?): List<T>? = value as? List<T>

inline fun <reified T> boxOrNull(value: Any?): Box<T>? = value as? Box<T>

fun kotlinDirect(): String =
    listOf(
        listOrNull<String>(listOf("a"))?.size,
        listOrNull<String>(listOf(1))?.size,
        listOrNull<String>("a"),
        boxOrNull<String>(Box("a"))?.let { "box" },
        boxOrNull<String>(Box(1))?.let { "box" },
        boxOrNull<String>("a"),
    ).joinToString(",")
