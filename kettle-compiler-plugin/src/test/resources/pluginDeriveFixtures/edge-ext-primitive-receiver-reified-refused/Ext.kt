package kettle.sample

inline fun <reified R : Any> Int.isA(): Boolean = (this as Any) is R

fun greet(name: String): String = "hello " + name
