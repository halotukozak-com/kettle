package kettle.sample

object StdlibSorting {
    fun <T : Comparable<T>> sortedOf(items: Iterable<T>): List<T> = items.sorted()
    fun <T : Comparable<T>> largest(a: T, b: T): T = maxOf(a, b)
    fun <T : Comparable<T>> smallest(a: T, b: T): T = minOf(a, b)
}

fun <T : Comparable<T>> Iterable<T>.sortedK(): List<T> = this.sorted()
