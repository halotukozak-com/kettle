package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun box(s: String): Box<String> = Box(s)

abstract class Source {
    abstract val b: Box<String>

    fun read(): String = b.v
}

interface Named {
    val label: Box<String>
}

class KotlinSource : Source() {
    override val b: Box<String> = Box("kotlin")
}

class KotlinNamed : Named {
    override val label: Box<String> = Box("named")
}

fun drive(source: Source, named: Named): String = source.read() + "/" + named.label.v
