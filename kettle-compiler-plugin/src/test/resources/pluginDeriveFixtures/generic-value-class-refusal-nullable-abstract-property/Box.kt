package kettle.sample

@JvmInline
value class Box<T>(val v: T)

interface Source {
    val b: Box<String>?
}

fun sanity(n: Int): Int = n + 1
