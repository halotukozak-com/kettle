package halotukozak.kettle.util

/** A list that structurally cannot be empty: [head] always exists, [tail] may be empty. */
class NonEmptyList<out T>(val head: T, val tail: List<T>) : AbstractList<T>() {
    override val size: Int get() = tail.size + 1

    override operator fun get(index: Int): T = if (index == 0) head else tail[index - 1]

    companion {
        operator fun <T> of(head: T, vararg tail: T): NonEmptyList<T> = NonEmptyList(head, tail.toList())
    }
}

inline fun <T, R> NonEmptyList<T>.map(transform: (T) -> R): NonEmptyList<R> =
    NonEmptyList(transform(head), tail.map(transform))

fun <T> nonEmptyListOf(head: T, vararg tail: T): NonEmptyList<T> = NonEmptyList(head, tail.toList())

fun <T> List<T>.toNonEmptyOrNull(): NonEmptyList<T>? = firstOrNull()?.let { NonEmptyList(it, drop(1)) }

fun <T> List<T>.toNonEmpty(): NonEmptyList<T> =
    toNonEmptyOrNull() ?: throw IllegalArgumentException("list must not be empty")
