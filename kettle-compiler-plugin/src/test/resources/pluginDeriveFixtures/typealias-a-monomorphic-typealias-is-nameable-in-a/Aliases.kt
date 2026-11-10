package kettle.sample

data class Box(val x: Int)

typealias Alias = Box
typealias Handler = (Int) -> String

fun unbox(b: Box): Int = b.x

fun apply(h: Handler, n: Int): String = h(n)
