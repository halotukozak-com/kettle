package kettle.sample

@JvmInline
value class Nel<out E> internal constructor(val all: List<E>)

@JvmName("nelOf")
fun <E> nelOf(head: E, vararg tail: E): Nel<E> = Nel(listOf(head) + tail.toList())
