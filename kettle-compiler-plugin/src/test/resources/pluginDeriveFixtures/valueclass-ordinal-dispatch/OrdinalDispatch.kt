package kettle.sample

@JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal> {
    override fun compareTo(other: Ordinal): Int = v - other.v
}

fun ordinalOrNull(x: Int): Ordinal? = Ordinal(x)
