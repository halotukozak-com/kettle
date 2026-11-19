package halotukozak.kettle.util

/** A list that structurally cannot be empty: [head] always exists, [tail] may be empty. */
public class NonEmptyList<out T>(public val head: T, public val tail: List<T>) : AbstractList<T>() {
    override val size: Int get() = tail.size + 1

    override operator fun get(index: Int): T = if (index == 0) head else tail[index - 1]

    companion {
        public operator fun <T> of(head: T, vararg tail: T): NonEmptyList<T> = NonEmptyList(head, tail.toList())
    }
}

public inline fun <T, R> NonEmptyList<T>.map(transform: (T) -> R): NonEmptyList<R> =
    NonEmptyList(transform(head), tail.map(transform))

internal fun <T> nonEmptyListOf(head: T, vararg tail: T): NonEmptyList<T> = NonEmptyList(head, tail.toList())

public fun <T> List<T>.toNonEmptyOrNull(): NonEmptyList<T>? = firstOrNull()?.let { NonEmptyList(it, drop(1)) }

public fun <T> List<T>.toNonEmpty(): NonEmptyList<T> =
    toNonEmptyOrNull() ?: throw IllegalArgumentException("list must not be empty")
