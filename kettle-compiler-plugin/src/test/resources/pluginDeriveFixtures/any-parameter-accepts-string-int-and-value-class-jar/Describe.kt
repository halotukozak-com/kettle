package kettle.sample

@JvmInline value class Meters(val v: Double)

fun describe(a: Any): String = when (a) {
    is Meters -> "meters:" + a.v
    is String -> "string:" + a
    is Int -> "int:" + a
    else -> "other"
}

class Printer {
    fun print(a: Any): String = describe(a)
    fun printNullable(a: Any?): String = if (a == null) "null" else describe(a)
}
