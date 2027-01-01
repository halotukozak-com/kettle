package kettle.sample

@JvmInline
value class Level(val raw: Int)

interface Gauge {
    fun base(): Int

    fun bump(by: Level, extra: Int = 1): Int = base() + by.raw * 2 + extra

    fun spread(vararg xs: Int, by: Level): Int = base() + by.raw + xs.sum()

    suspend fun later(by: Level): Int = base() + by.raw
}

class KotlinOverridingGauge : Gauge {
    override fun base(): Int = 10

    override fun bump(by: Level, extra: Int): Int = base() + by.raw * 5 + extra
}

fun level(n: Int): Level = Level(n)

fun drive(gauge: Gauge): String = "${gauge.bump(Level(3))}/${gauge.bump(Level(3), 7)}"
