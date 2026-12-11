package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun box(s: String): Box<String> = Box(s)

class Holder(val b: Box<String>, val n: Int) {
    fun describe(): String = "${b.v}:$n"
}
