package kettle.sample

@JvmInline
value class Box<T>(val v: T)

context(b: Box<String>)
fun ctxOnly(): String = "top:" + b.v

context(b: Box<String>)
fun ctxWithParam(n: Int, s: String): String = "$n$s" + b.v

context(b: Box<String>, other: Box<Int>)
fun twoContexts(): String = b.v + other.v

class Holder(val tag: String) {
    context(b: Box<String>)
    fun member(n: Int): String = tag + n + b.v
}
