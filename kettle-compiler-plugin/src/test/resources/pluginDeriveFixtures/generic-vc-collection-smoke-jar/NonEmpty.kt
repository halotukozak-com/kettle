package kettle.sample

@JvmInline
value class Nel<out E> internal constructor(val all: List<E>) {
    fun <T> flatMap(transform: (E) -> Nel<T>): Nel<T> = Nel(all.flatMap { transform(it).all })

    fun distinct(): Nel<E> = Nel(all.distinct())

    fun toNonEmptySet(): Nes<E> = Nes(all.toSet())
}

@JvmInline
value class Nes<out E> internal constructor(val all: Set<E>)

fun <E> nelOf(head: E, vararg tail: E): Nel<E> = Nel(listOf(head) + tail.toList())

fun <E> Iterable<E>.toNonEmptyListOrNull(): Nel<E>? = toList().let { if (it.isEmpty()) null else Nel(it) }
