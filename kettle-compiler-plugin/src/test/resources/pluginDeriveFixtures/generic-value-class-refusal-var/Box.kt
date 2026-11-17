package kettle.sample

@JvmInline
value class Box<T>(val v: T)

var current: Box<String> = Box("a")

fun sanity(n: Int): Int = n + 1
