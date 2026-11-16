package kettle.sample

@JvmInline
value class Box<T>(val v: T)

@JvmInline
value class CBox<T : CharSequence>(val v: T)

fun describe(b: Box<String>): String = "s:" + b.v

fun describe(b: Box<Int>, n: Int): String = "i:" + (b.v + n)

fun nest(b: Box<Box<String>>): String = "n:" + b.v.v

fun bounded(b: CBox<String>): Int = b.v.length

fun boundedBox(s: String): CBox<String> = CBox(s)

class Holder {
    fun take(b: Box<String>): String = "t:" + b.v
}
