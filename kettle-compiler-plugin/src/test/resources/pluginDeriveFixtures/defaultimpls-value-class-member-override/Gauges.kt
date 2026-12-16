package kettle.sample

@JvmInline
value class Level(val raw: Int)

interface Gauge {
    fun base(): Int

    fun bump(by: Level): Int = base() + by.raw * 2

    fun twice(by: Level): Int = bump(by) + bump(by)
}

class KotlinGauge : Gauge {
    override fun base(): Int = 10
}

class KotlinOverridingGauge : Gauge {
    override fun base(): Int = 10

    override fun bump(by: Level): Int = base() + by.raw * 5
}

fun level(n: Int): Level = Level(n)

fun drive(gauge: Gauge): String = "${gauge.bump(Level(3))}/${gauge.twice(Level(3))}"
