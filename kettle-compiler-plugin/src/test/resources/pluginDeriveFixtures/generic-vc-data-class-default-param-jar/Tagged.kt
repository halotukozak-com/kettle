package kettle.sample

@JvmInline
value class Wrap<T>(val v: T)

fun wrap(s: String): Wrap<String> = Wrap(s)

data class Tagged(val w: Wrap<String>, val label: String = "none")
