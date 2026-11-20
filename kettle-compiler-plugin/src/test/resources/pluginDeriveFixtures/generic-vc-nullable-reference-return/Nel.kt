package kettle.sample

@JvmInline
value class Nel<out E>(val all: List<E>) {
    fun size(): Int = all.size
}

@JvmInline
value class Uniq<out E>(val all: Set<E>)

fun <T> Iterable<T>.toNelOrNull(): Nel<T>? = toList().let { if (it.isEmpty()) null else Nel(it) }

fun <T> List<T>.wrapOrNull(): Nel<T>? = if (isEmpty()) null else Nel(this)

fun <T> Iterable<T>.toUniqOrNull(): Uniq<T>? = toSet().let { if (it.isEmpty()) null else Uniq(it) }

fun <T> Set<T>.wrapUniqOrNull(): Uniq<T>? = if (isEmpty()) null else Uniq(this)

fun nelOfIntsOrNull(n: Int): Nel<Int>? = if (n <= 0) null else Nel(List(n) { it })

class Holder {
    fun <T> wrapOrNull(items: List<T>): Nel<T>? = if (items.isEmpty()) null else Nel(items)
}
