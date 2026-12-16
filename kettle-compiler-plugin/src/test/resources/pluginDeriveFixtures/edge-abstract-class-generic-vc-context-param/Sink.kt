package kettle.sample

@JvmInline
value class Box<T>(val v: T)

abstract class Sink {
    context(b: Box<String>)
    abstract fun put(n: Int): String
}

class KotlinSink : Sink() {
    context(b: Box<String>)
    override fun put(n: Int): String = "kotlin:" + b.v + n
}

fun drive(sink: Sink, box: Box<String>): String = context(box) { sink.put(1) }
