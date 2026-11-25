package kettle.sample

@JvmInline
value class Box<T>(val v: T)

suspend fun load(b: Box<String>): String = b.v

fun sanity(n: Int): Int = n + 1
