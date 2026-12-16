package kettle.sample

@JvmInline
value class Box<T>(val v: T)

@JvmInline
value class Meters(val v: Int)

abstract class Sink {
    abstract fun Box<String>.put(n: Int): String

    abstract fun Meters.scale(n: Int): String
}

class KotlinSink : Sink() {
    override fun Box<String>.put(n: Int): String = "kotlin:" + v + n

    override fun Meters.scale(n: Int): String = "kotlin:" + (v * n)
}

fun drive(sink: Sink): String = with(sink) { Box("x").put(1) + "," + Meters(2).scale(3) }
