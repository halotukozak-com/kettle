package kettle.sample

open class Digest(val seed: Int) {
    @get:JvmName("hash")
    val hash: String
        get() = "h$seed"

    val size: Int
        @JvmName("size") get() = seed * 2

    @JvmName("-deprecated_size")
    fun size() = size
}

abstract class Wrapper(
    @get:JvmName("delegate")
    val delegate: Digest,
)

class Holder {
    @get:JvmName("part")
    val part = object : Comparable<Int> {
        override fun compareTo(other: Int): Int = 0
    }

    @JvmName("-deprecated_part")
    fun part() = part
}
