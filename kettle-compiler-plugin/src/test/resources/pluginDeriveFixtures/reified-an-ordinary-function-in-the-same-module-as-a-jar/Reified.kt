package kettle.sample

inline fun <reified T> isInstanceOfT(x: Any?): Boolean = x is T

inline fun <reified T> classNameOfT(): String = T::class.java.simpleName

fun greet(name: String): String = "hello " + name
