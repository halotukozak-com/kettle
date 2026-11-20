package kettle.sample

@JvmInline
value class Nel<out E> internal constructor(val all: List<E>) {
    companion object {
        fun <E> of(head: E, vararg tail: E): Nel<E> = Nel(listOf(head) + tail.toList())

        fun <E> of(values: Iterable<E>): Nel<E> = Nel(values.toList())
    }
}
