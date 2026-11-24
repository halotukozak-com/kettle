package kettle.sample

@JvmInline
value class Tally<T>(val items: List<T>)

fun <T> tallyOf(vararg xs: T): Tally<T> = Tally(xs.toList())

class Ledger(private val n: Int) {
    operator fun plus(t: Tally<String>): Ledger = Ledger(n + t.items.size)

    fun total(): Int = n
}
