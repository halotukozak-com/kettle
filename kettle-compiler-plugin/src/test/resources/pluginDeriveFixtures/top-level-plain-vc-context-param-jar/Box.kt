package kettle.sample

@JvmInline
value class Box(val v: Int)

context(b: Box)
fun ctxOnly(): String = "top:" + b.v

context(b: Box)
fun ctxWithParam(n: Int, s: String): String = "$n$s" + b.v

class Holder(val tag: String) {
    context(b: Box)
    fun member(n: Int): String = tag + n + b.v
}
