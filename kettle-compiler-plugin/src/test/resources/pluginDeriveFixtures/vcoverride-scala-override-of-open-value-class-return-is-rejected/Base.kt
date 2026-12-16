package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

open class Base {
    open fun next(): Ordinal = Ordinal(1)
}
