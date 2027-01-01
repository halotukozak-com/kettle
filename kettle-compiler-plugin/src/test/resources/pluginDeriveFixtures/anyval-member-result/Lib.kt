package kettle.anyvalresult

@JvmInline
value class Meters(val v: Double) {
    fun check(r: Result<Int>): Int = r.getOrDefault(-1) + v.toInt()

    fun parse(text: String): Result<Int> = runCatching { text.toInt() + v.toInt() }
}

class Plain {
    fun check(r: Result<Int>): Int = r.getOrDefault(-1)
}

fun ok(n: Int): Result<Int> = Result.success(n)
