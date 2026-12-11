package kettle.sample

@JvmInline
value class Box<T>(val v: T)

interface Sink {
    context(b: Box<String>)
    fun put(n: Int): String
}

class KotlinSink : Sink {
    context(b: Box<String>)
    override fun put(n: Int): String = "kotlin:" + b.v + n
}

context(b: Box<String>)
fun drive(sink: Sink): String = sink.put(1)
