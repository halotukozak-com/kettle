package kettle.nothing

fun boom(message: String): Nothing = throw IllegalStateException(message)
fun StringBuilder.failInto(message: String): Nothing {
    append(message)
    throw IllegalStateException(toString())
}
fun <A> pick(value: A, thisRef: Nothing?): A = value
fun pickInt(x: Int, n: Nothing?): Int = x
object Halt {
    fun now(reason: String): Nothing = throw IllegalStateException(reason)
}
