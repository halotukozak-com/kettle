package kettle.sample

@JvmInline
value class Box<T : CharSequence>(val v: T)

fun id(b: Box<String>): String = b.v
