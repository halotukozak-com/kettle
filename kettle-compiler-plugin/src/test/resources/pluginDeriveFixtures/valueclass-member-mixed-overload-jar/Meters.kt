package kettle.sample

@JvmInline
value class Offset(val units: Long)

@JvmInline
value class Span(val units: Long)

interface Adjuster {
    fun adjust(times: Int, by: Span): Long
}

@JvmInline
value class Meters(val value: Long) : Adjuster {
    override fun adjust(times: Int, by: Span): Long = value + times * by.units

    fun adjust(times: Int, by: Offset): Long = value - times * by.units
}

fun meters(): Meters = Meters(100)

fun offset(): Offset = Offset(1)

fun span(): Span = Span(10)
