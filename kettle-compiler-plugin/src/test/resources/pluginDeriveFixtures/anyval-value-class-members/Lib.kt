package kettle.anyvalself

@JvmInline
value class Meters(val value: Int) {
    operator fun plus(other: Meters): Meters = Meters(value + other.value)

    fun times(factor: Int): Meters = Meters(value * factor)

    fun plusRaw(other: Int): Int = value + other

    fun isLong(): Boolean = value > 100

    fun feet(): Double = value * 3.0

    val doubled: Meters get() = Meters(value * 2)

    val label: String get() = "m=$value"

    val isZero: Boolean get() = value == 0
}

fun total(a: Meters, b: Meters): Meters = a + b
