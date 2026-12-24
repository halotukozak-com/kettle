package kettle.sample

class Source(val bytes: List<Int>) {
    @JvmName("-read")
    inline fun <T> read(action: (List<Int>) -> T): T = action(bytes)

    @JvmName("getByte")
    operator fun get(index: Int): Int = bytes[index]

    @JvmName("-deprecated_getByte")
    fun getByte(index: Int): Int = this[index]
}
