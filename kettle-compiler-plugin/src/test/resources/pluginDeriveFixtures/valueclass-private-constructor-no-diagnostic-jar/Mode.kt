package kettle.sample

@JvmInline
value class Mode private constructor(private val bits: Int) {
    operator fun contains(other: Mode): Boolean = bits or other.bits == bits

    operator fun plus(other: Mode): Mode = Mode(bits or other.bits)

    companion object {
        val READ: Mode = Mode(1)
        val WRITE: Mode = Mode(2)
    }
}
