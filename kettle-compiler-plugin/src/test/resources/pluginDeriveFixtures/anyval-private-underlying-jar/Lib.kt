package kettle.anyval

@JvmInline
value class Secret(private val raw: Long) {
    fun peek(): Long = raw
}

fun hide(raw: Long): Secret = Secret(raw)

fun peekOf(s: Secret): Long = s.peek()

fun swap(s: Secret, t: Secret): Secret = t
