package kettle.sample

@JvmInline
value class Meters(val v: Double) {
    fun plus(other: Meters, label: String = "m"): String = label + (v + other.v)

    fun scaled(by: Int = 2): Meters = Meters(v * by)

    fun shifted(by: Meters = Meters(1.0), times: Int = 1): Meters = Meters(v + by.v * times)
}
