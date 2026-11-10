package kettle.sample

interface Svc {
    fun bar(x: Int = 5): String
    fun two(a: String, b: Int = 3): String
}

class SvcImpl : Svc {
    override fun bar(x: Int): String = "impl:" + x
    override fun two(a: String, b: Int): String = a + b
}

abstract class Base {
    abstract fun baz(x: Int = 7): Int
}

class BaseImpl : Base() {
    override fun baz(x: Int): Int = x * 2
}

interface Greeting {
    fun hello(): String = "hi"
}
