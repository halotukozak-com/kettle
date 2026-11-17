package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun greet(b: Box<String>, n: Int = 1): String = b.v + n

fun sanity(n: Int): Int = n + 1
