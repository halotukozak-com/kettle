package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

interface Handler {
    fun handle(o: Ordinal, step: Int = 10): Int

    fun next(o: Ordinal = Ordinal(7)): Ordinal

    fun sum(o: Ordinal, vararg rest: Int): Int
}

abstract class Shifter {
    abstract fun shift(o: Ordinal, by: Int = 3): Ordinal

    abstract fun total(o: Ordinal, vararg rest: Int): Int
}

fun callHandler(h: Handler): String =
    "${h.handle(Ordinal(1))},${h.next().v},${h.sum(Ordinal(1), 2, 3)}"

fun callShifter(s: Shifter): String = "${s.shift(Ordinal(1)).v},${s.total(Ordinal(1), 2, 3)}"

fun kotlinHandler(): Handler = object : Handler {
    override fun handle(o: Ordinal, step: Int): Int = o.v + step + 100

    override fun next(o: Ordinal): Ordinal = Ordinal(o.v + 100)

    override fun sum(o: Ordinal, vararg rest: Int): Int = o.v + rest.sum() + 100
}

fun kotlinShifter(): Shifter = object : Shifter() {
    override fun shift(o: Ordinal, by: Int): Ordinal = Ordinal(o.v + by + 100)

    override fun total(o: Ordinal, vararg rest: Int): Int = o.v + rest.sum() + 100
}
