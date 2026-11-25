package kettle.sample

@JvmInline
value class Box<T>(val v: T)

@JvmInline
value class CBox<T : CharSequence>(val v: T)

fun Box<String>.shout(): String = v.uppercase()

fun Box<Int>.twice(): Int = v * 2

fun Box<Box<String>>.deep(): String = v.v + "!"

fun CBox<String>.size(): Int = v.length

fun boundedBox(s: String): CBox<String> = CBox(s)
