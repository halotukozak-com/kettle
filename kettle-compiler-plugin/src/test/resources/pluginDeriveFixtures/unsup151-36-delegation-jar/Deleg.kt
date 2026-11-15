package kettle.sample

inline fun <reified T> isInstance(x: Any?): Boolean = x is T

inline fun <reified T> viaIsInstance(x: Any?): Boolean = isInstance<T>(x)

fun greet(name: String): String = "hello " + name
