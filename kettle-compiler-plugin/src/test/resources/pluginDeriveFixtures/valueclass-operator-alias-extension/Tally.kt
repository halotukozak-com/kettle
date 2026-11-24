package kettle.sample

@JvmInline
value class Tally<T>(val items: List<T>)

operator fun <T> Tally<T>.plus(other: Tally<T>): Tally<T> = Tally(items + other.items)

fun <T> tallyOf(vararg xs: T): Tally<T> = Tally(xs.toList())

fun <T> Tally<T>.size(): Int = items.size
