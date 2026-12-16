package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun show(b: Box<String>?): String = b?.v ?: "none"
