package kettle.sample

interface NonEmptyCollection<out E> {
    fun distinct(): NonEmptyCollection<E>

    fun <T> map(transform: (E) -> T): NonEmptyCollection<T>
}

@JvmInline
value class Nel<out E> internal constructor(val all: List<E>) : NonEmptyCollection<E> {
    override fun distinct(): Nel<E> = Nel(all.distinct())

    override fun <T> map(transform: (E) -> T): Nel<T> = Nel(all.map(transform))

    fun <K> distinctBy(selector: (E) -> K): Nel<E> = Nel(all.distinctBy(selector))

    fun <T> mapIndexed(transform: (Int, E) -> T): Nel<T> = Nel(all.mapIndexed(transform))

    fun <T> flatMap(transform: (E) -> Nel<T>): Nel<T> = Nel(all.flatMap { transform(it).all })
}

fun <E> nelOf(head: E, tail: List<E>): Nel<E> = Nel(listOf(head) + tail)
