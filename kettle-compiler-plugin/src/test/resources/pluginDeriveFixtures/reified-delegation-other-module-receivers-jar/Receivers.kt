package kettle.sample.receivers

inline fun <reified T> fromList(xs: List<Any?>): List<T> = xs.filterIsInstance<T>()

inline fun <reified T> fromArray(xs: Array<Any?>): List<T> = xs.filterIsInstance<T>()

inline fun <reified T> countOf(xs: List<Any?>, extra: Int = 1): Int = xs.filterIsInstance<T>().size + extra

fun expectedMixed(): String =
    listOf<Any?>("a", 1, "b", 2).let {
        "${fromList<String>(it)}/${fromArray<Int>(it.toTypedArray())}/${countOf<Int>(it)}/${countOf<Int>(it, 5)}"
    }
