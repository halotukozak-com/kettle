package kettle.dottedfile

typealias Handler = (Int) -> String

fun twice(h: Handler, n: Int): String = h(n) + h(n)

val GREETING: String = "hi"
