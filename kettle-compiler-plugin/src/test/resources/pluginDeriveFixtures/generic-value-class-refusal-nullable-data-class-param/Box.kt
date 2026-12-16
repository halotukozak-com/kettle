package kettle.sample

@JvmInline
value class Box<T>(val v: T)

data class Holder(val b: Box<String>?)

fun sanity(n: Int): Int = n + 1
