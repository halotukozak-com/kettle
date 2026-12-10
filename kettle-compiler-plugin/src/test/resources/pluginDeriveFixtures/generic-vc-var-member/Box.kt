package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun box(s: String): Box<String> = Box(s)

class Holder {
    var b: Box<String> = Box("a")
}
