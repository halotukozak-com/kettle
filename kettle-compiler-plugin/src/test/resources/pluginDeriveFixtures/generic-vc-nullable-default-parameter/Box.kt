package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun withDefault(b: Box<String>? = null, n: Int = 1): String = (if (b == null) "none" else "some:" + b.v) + n

class Greeter {
    fun greet(b: Box<String>? = null, n: Int = 1): String = (if (b == null) "none" else "some:" + b.v) + n

    fun pass(b: Box<String>? = null, n: Int = 1): Box<String>? = if (n > 1) b else null
}
