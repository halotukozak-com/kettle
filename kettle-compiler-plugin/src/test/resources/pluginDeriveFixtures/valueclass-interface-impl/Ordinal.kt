package kettle.sample

@JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal> {
    override fun compareTo(other: Ordinal): Int = v - other.v
}

fun bumpOrdinal(o: Ordinal): Ordinal = Ordinal(o.v + 1)
fun sanityI(x: Int): Int = x
