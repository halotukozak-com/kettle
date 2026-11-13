package kettle.sample

inline fun <reified A, reified B> either(n: Long, x: Any?): Boolean = n > 0L && (x is A || x is B)

fun greet(name: String): String = "hello " + name
