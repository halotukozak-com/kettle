package kettle.anyvalmembers

@JvmInline
value class Percent(val value: Int) {
    init {
        require(value in 0..100) { "percent out of range: $value" }
    }
}

class Account(var balance: Int) {
    fun deposit(p: Percent): Percent = Percent(p.value / 2)

    fun rate(): Percent = Percent(balance % 100)

    val limit: Percent get() = Percent(50)

    fun sumAll(ps: List<Percent>): Int = ps.sumOf { it.value }

    fun Percent.scaled(by: Int): Percent = Percent(value * by)

    fun scaleIt(p: Percent): Percent = p.scaled(2)
}

object Registry {
    fun normalise(p: Percent): Percent = Percent(p.value / 10)
}

interface Sink {
    fun put(p: Percent): Int

    fun current(): Percent
}

class KotlinSink : Sink {
    override fun put(p: Percent): Int = p.value + 1

    override fun current(): Percent = Percent(9)
}

fun drive(s: Sink): String = "${s.put(Percent(5))}/${s.current().value}"
