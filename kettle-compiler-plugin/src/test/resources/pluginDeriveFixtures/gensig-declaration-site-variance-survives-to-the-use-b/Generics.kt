package kettle.sample

class Box<out A>(val value: A)

class Boxes {
    fun unwrap(b: Box<String>): String = b.value

    fun describe(b: Box<Int>): String = "box(" + b.value + ")"
}

fun <A> A.boxed(): Box<A> = Box(this)

fun <A> unboxOrDefault(b: Box<A>, fallback: A): A = b.value ?: fallback
