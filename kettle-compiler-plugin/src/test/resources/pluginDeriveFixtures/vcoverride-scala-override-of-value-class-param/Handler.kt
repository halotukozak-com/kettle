package kettle.sample

@JvmInline
value class Ordinal(val v: Int)

interface Handler {
    fun handle(o: Ordinal): Int
}

fun callHandler(h: Handler, v: Int): Int = h.handle(Ordinal(v))

fun kotlinHandler(): Handler = object : Handler {
    override fun handle(o: Ordinal): Int = o.v + 100
}
