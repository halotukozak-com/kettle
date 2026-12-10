package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun box(s: String): Box<String> = Box(s)

var current: Box<String> = Box("a")
