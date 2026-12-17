package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

open class Base {
    open val first: Ordinal = Ordinal(1)

    fun read(): Int = first.v
}

open class KotlinMiddle : Base() {
    override val first: Ordinal = Ordinal(2)
}
