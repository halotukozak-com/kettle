package kettle.sample

@JvmInline
value class Box<T>(val v: T)

interface Sink {
    fun Box<String>.put(): String
}

fun sanity(n: Int): Int = n + 1
