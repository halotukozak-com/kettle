package kettle.sample

@JvmInline value class Meters(val v: Double)

open class Handler {
    open fun handle(a: Any): String = "base:" + a
}

fun dispatch(h: Handler, a: Any): String = h.handle(a)
