package kettle.sample

@JvmInline
value class Box<T>(val v: T)

open class Base {
    open val b: Box<String>? = Box("a")
}

class Derived : Base() {
    override val b: Box<String>? = Box("b")
}

fun sanity(n: Int): Int = n + 1
