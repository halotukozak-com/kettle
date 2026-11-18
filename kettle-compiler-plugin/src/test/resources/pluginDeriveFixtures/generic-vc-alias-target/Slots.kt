package kettle.sample

@JvmInline
value class Wrapped<T>(val value: T)

typealias Slot<T> = Wrapped<T>

typealias Name = Wrapped<String>

fun describe(name: Name): String = "name:" + name.value

fun stillWorks(): String = "ok"
