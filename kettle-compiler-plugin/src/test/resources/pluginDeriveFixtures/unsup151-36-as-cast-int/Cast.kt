package kettle.sample

inline fun <reified T> castTo(x: Any?): T = x as T

fun greet(name: String): String = "hello " + name
