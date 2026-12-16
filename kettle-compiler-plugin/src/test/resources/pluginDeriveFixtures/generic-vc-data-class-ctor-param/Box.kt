package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun box(s: String): Box<String> = Box(s)

data class Holder(val b: Box<String>)
