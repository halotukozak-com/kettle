package kettle.sample

@JvmInline
value class Wrapped<T>(val value: T)

typealias Slot<T> = Wrapped<T>

fun stillWorks(): String = "ok"
