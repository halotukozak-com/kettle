package kettle.anyvalmutmember

object Sink {
    var last: Double = 0.0
}

@JvmInline
value class Meters(val value: Double) {
    var recorded: Double
        get() = Sink.last + value
        set(v) {
            Sink.last = v
        }
}

fun viaKotlin(m: Meters): String {
    m.recorded = 10.0
    return m.recorded.toString()
}
