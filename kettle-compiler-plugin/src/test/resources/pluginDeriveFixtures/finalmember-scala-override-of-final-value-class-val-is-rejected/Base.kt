package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

open class Base {
    val first: Ordinal = Ordinal(1)

    fun read(): Int = first.v
}
