package kettle.sample

inline fun <reified T> kindOf(value: Any?): Boolean = value is T

@Deprecated(level = DeprecationLevel.HIDDEN, message = "Kept for binary compatibility")
fun kindOf(value: Any?): Boolean = false

fun visible(): String = "visible"
