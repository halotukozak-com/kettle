package kettle.sample

@JvmInline
value class Wrap<T>(val v: T)

data class Tagged(val w: Wrap<String>, val label: String = "none")

fun sanity(n: Int): Int = n + 1
