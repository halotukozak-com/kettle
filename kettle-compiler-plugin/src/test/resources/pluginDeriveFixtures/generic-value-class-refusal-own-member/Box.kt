package kettle.sample

@JvmInline
value class Box<T>(val v: T)

@JvmInline
value class Wrapper<T>(val v: T) {
    suspend fun same(o: Wrapper<T>): Wrapper<T> = o
}

fun sanity(n: Int): Int = n + 1
