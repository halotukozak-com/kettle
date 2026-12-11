package kettle.sample

@JvmInline
value class Box<T>(val v: T)

interface Sink {
    fun Box<String>.put(n: Int): String
}

class KotlinSink : Sink {
    override fun Box<String>.put(n: Int): String = "kotlin:" + v + n
}

fun drive(sink: Sink): String = with(sink) { Box("x").put(1) }
