package kettle.sample

@JvmInline
value class Box(val v: Int)

abstract class Sink {
    context(b: Box)
    abstract fun put(n: Int): String
}

class KotlinSink : Sink() {
    context(b: Box)
    override fun put(n: Int): String = "kotlin:" + b.v + n
}

fun drive(sink: Sink, box: Box): String = context(box) { sink.put(1) }
