package kettle.sample

@JvmInline
value class Box<T>(val v: T)

interface Sink {
    fun put(b: Box<String>?): String
}

fun sanity(n: Int): Int = n + 1
