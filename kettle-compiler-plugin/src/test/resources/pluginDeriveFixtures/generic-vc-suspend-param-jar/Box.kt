package kettle.sample

@JvmInline
value class Box<T>(val v: T)

suspend fun take(b: Box<String>): String = "top:" + b.v

suspend fun takeTwo(n: Int, b: Box<String>, s: String): String = "$n$s" + b.v

class Taker {
    suspend fun take(b: Box<String>): String = "member:" + b.v
}
