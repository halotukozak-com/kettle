package kettle.anyvalgenmember

@JvmInline
value class Meters(val value: Double) {
    fun <T> tag(t: T): T = t

    fun <T : Comparable<T>> larger(a: T, b: T): T = if (a >= b) a else b

    fun <T> pair(t: T): List<T> = listOf(t, t)
}

fun tagged(m: Meters): String = m.tag("kt-" + m.value)
