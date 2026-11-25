package kettle.sample

class Adder(private val step: Int) : (Int) -> String {
    override fun invoke(p1: Int): String = (p1 + step).toString()
}

class Greeter : () -> String {
    override fun invoke(): String = "hello"
}

fun <A, B> applyTo(f: (A) -> B, a: A): B = f(a)
