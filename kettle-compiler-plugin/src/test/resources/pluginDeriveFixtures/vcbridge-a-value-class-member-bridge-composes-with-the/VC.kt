package kettle.sample

@JvmInline value class Label(val text: String)

@JvmInline value class Distance(val metres: Double) : Comparable<Distance> {
    operator fun plus(other: Distance): Distance = Distance(metres + other.metres)
    fun between(low: Distance, high: Distance): Distance = Distance(maxOf(low.metres, minOf(metres, high.metres)))
    fun label(): Label = Label("m:" + metres)
    fun scaled(factor: Int): Double = metres * factor
    override fun compareTo(other: Distance): Int = metres.compareTo(other.metres)
}
