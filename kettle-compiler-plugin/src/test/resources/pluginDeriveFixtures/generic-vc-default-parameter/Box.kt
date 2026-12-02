package kettle.sample

@JvmInline
value class Box<T>(val v: T)

fun greet(b: Box<String>, n: Int = 1): String = b.v + n

fun wrap(s: String, n: Int = 1): Box<String> = Box(s + n)

fun Box<String>.shout(n: Int = 1): String = v.uppercase() + n

class Greeter {
    fun greet(b: Box<String>, n: Int = 1): String = b.v + n

    fun wrap(s: String, n: Int = 1): Box<String> = Box(s + n)

    fun Box<String>.shout(n: Int = 1): String = v.uppercase() + n

    fun callShout(b: Box<String>): String = b.shout()
}
