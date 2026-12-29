package kettle.anyvalsuspmember

@JvmInline
value class Meters(val value: Double) {
    suspend fun delayed(): Meters = this

    suspend fun plus(n: Int): Double = value + n
}

suspend fun viaKotlin(m: Meters): String = m.plus(1).toString() + "/" + m.delayed().value
