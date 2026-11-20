package kettle.sample

@JvmInline
value class Nel<out E> internal constructor(val all: List<E>) {
    fun toNes(): Nes<E> = Nes(all.toSet())
}

@JvmInline
value class Nes<out E> internal constructor(val all: Set<E>) {
    fun distinct(): Nel<E> = Nel(all.toList())

    fun <T> flatMap(transform: (E) -> Nes<T>): Nes<T> = Nes(all.flatMap { transform(it).all }.toSet())

    fun plus(other: Nes<@UnsafeVariance E>): Nes<E> = Nes(all + other.all)
}

fun <E> nelOf(head: E, tail: List<E>): Nel<E> = Nel(listOf(head) + tail)
