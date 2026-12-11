package kettle.sample

@JvmInline
value class Box<T>(val v: T)

context(b: Box<String>)
suspend fun ctx(): String = b.v

fun sanity(n: Int): Int = n + 1
