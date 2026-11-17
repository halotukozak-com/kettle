package kettle.sample

inline fun <reified T> isA(x: Any?, fallback: Boolean = false): Boolean = x is T || fallback

inline fun <reified T> describe(x: Any?, prefix: String = "is", suffix: String = "!"): String =
    prefix + " " + (x is T) + suffix

fun greet(name: String): String = "hello " + name
