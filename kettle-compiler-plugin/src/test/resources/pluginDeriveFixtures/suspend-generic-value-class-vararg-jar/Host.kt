package kettle.sample

@JvmInline
value class Box<T>(val value: T)

class Host {
    suspend fun total(x: Box<Int>, vararg rest: Int): Box<Int> = Box(x.value + rest.sum())
}
