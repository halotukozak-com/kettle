package kettle.surface

/** Generic class with a primitive-typed constructor parameter, a member function and a property. */
class Box<T>(val item: T) {
    fun get(): T = item

    fun describe(label: String): String = label + item
}

/** Object with a property and a function. */
object Registry {
    val size: Int = 3

    fun greet(): String = "registry"
}

/** Interface with an abstract and a default method. */
interface Greeter {
    fun name(): String

    fun greet(): String = "hi " + name()
}

enum class Color { RED, GREEN }

class Counter {
    var count: Int = 0

    fun inc(): Int = ++count
}

fun twice(n: Int): Int = n * 2

val answer: Int = 42

fun String.shout(): String = uppercase() + "!"

/** Two overloads of one name: no unambiguous function-value reference exists for either. */
fun pick(n: Int): Int = n

fun pick(s: String): String = s

/** A class nested in a class and a class nested in an object. */
class Holder {
    class Nested(val v: Int)
}

object Namespace {
    class Inner(val v: Int)
}
