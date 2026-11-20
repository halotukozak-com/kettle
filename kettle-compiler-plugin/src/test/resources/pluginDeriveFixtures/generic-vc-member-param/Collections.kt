package kettle.sample

interface NonEmptyCollection<out E> {
    operator fun plus(elements: Iterable<@UnsafeVariance E>): NonEmptyCollection<E>

    operator fun plus(element: @UnsafeVariance E): NonEmptyCollection<E>
}

@JvmInline
value class Nel<out E> internal constructor(val all: List<E>) : NonEmptyCollection<E> {
    operator fun plus(l: Nel<@UnsafeVariance E>): Nel<E> = Nel(all + l.all)

    override operator fun plus(elements: Iterable<@UnsafeVariance E>): Nel<E> = Nel(all + elements)

    override operator fun plus(element: @UnsafeVariance E): Nel<E> = Nel(all + element)

    fun <T, Z> zip(other: Nel<T>, transform: (E, T) -> Z): Nel<Z> =
        Nel(all.zip(other.all).map { (e, t) -> transform(e, t) })

    fun <T> coflatMap(f: (Nel<E>) -> T): Nel<T> = Nel(all.indices.map { f(Nel(all.drop(it))) })
}

fun <E> nelOf(head: E, tail: List<E>): Nel<E> = Nel(listOf(head) + tail)
