package kettle.sample

inline fun <reified T> isA(x: Any?): Boolean = x is T

fun greet(name: String): String = "hello " + name
