package kettle.sample

inline fun <reified T : Any> items(value: T): String {
    val render: (Any?) -> Int = { element -> arrayOf<Any?>(element, value).size }
    return "${T::class.java.simpleName}:${render(value)}"
}

inline fun <reified T : Any> kindOf(value: T): String = T::class.java.simpleName
