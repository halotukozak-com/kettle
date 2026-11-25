package kettle.sample

class Box<T>(val value: T)

inline fun <reified T> nullableElements(value: Any?): List<T?>? = value as? List<T?>

inline fun <reified T> nestedMap(value: Any?): Map<String, List<T>>? = value as? Map<String, List<T>>

inline fun <reified T> listOfArrays(value: Any?): List<Array<T>>? = value as? List<Array<T>>

inline fun <reified T> boxOfList(value: Any?): Box<List<T>>? = value as? Box<List<T>>

inline fun <reified T> listOrThrow(value: Any?): List<T> = value as List<T>

fun kotlinDirect(): String =
    listOf(
        nullableElements<String>(listOf("a", null))?.size,
        nullableElements<String>("a"),
        nestedMap<String>(mapOf("k" to listOf("v")))?.size,
        nestedMap<String>(listOf("a")),
        listOfArrays<String>(listOf(arrayOf("a")))?.size,
        listOfArrays<String>("a"),
        boxOfList<String>(Box(listOf("a")))?.let { "box" },
        boxOfList<String>("a"),
        listOrThrow<String>(listOf("a", "b")).size,
    ).joinToString(",")
