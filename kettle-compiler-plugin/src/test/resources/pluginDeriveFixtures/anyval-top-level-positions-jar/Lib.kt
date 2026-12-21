package kettle.anyval

@JvmInline
value class Percent(val value: Int) {
    init {
        require(value in 0..100) { "percent out of range: $value" }
    }
}

@JvmInline
value class Flag(val isOn: Boolean)

@JvmInline
value class Ticks(val count: Long)

fun double(p: Percent): Percent = Percent(p.value * 2)

fun mint(raw: Int): Percent = Percent(raw)

fun describe(p: Percent): String = "p=" + p.value

fun Percent.plusOne(): Percent = Percent(value + 1)

fun total(ps: List<Percent>): Percent = Percent(ps.sumOf { it.value })

fun firstOf(ps: List<Percent>): Percent = ps.first()

fun applyTwice(f: (Percent) -> Percent, p: Percent): Percent = f(f(p))

fun <T> keep(t: T): T = t

fun flip(f: Flag): Flag = Flag(!f.isOn)

fun tick(t: Ticks, by: Long): Ticks = Ticks(t.count + by)

fun both(p: Percent, t: Ticks): Long = p.value + t.count

fun sameName(p: Percent): String = "percent"

fun sameName(n: Long): String = "long"

val topPercent: Percent = Percent(7)

var currentPercent: Percent = Percent(1)

val derivedPercent: Percent = Percent(topPercent.value + 1)
