package kettle.kmpdefault
actual fun greet(name: String): String = "hello, " + name
actual fun sum3(a: Int, b: Int, c: Int): Int = a + b + c
actual fun middle(a: Int, b: Int, c: Int): Int = a + b + c
actual class Greeter actual constructor(private val prefix: String) {
    actual fun hello(name: String): String = prefix + ", " + name
}
