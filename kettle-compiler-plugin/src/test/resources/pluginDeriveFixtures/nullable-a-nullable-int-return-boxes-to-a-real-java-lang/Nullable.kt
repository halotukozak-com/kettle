package kettle.sample

fun greetNullable(name: String?): String = "hello " + (name ?: "nobody")

fun greetNonNull(name: String): String = "hello " + name

fun findEven(x: Int): Int? = if (x % 2 == 0) x else null
