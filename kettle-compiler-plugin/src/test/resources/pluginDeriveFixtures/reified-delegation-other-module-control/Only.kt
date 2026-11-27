package kettle.sample

inline fun <reified T> onlyOf(xs: List<Any?>): List<T> = xs.filterIsInstance<T>()

fun kotlinDirect(): String = onlyOf<String>(listOf("a", 1, "b", null)).toString()
