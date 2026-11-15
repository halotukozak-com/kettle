package kettle.sample

inline fun <reified T> clsOf(): Class<T> = T::class.java

fun greet(name: String): String = "hello " + name
