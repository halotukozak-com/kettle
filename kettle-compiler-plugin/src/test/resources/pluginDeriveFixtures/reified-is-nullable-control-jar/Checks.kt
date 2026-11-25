package kettle.sample

inline fun <reified T> isNullable(value: Any?): Boolean = value is T?

fun greet(name: String): String = "hello " + name
