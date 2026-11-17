package kettle.sample

inline fun <reified T> countOf(vararg xs: Any?): Int = xs.count { it is T }

fun greet(name: String): String = "hello " + name
