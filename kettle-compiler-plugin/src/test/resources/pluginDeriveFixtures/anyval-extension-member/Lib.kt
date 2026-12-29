package kettle.anyvalextmember

@JvmInline
value class Meters(val value: Double) {
    fun Int.scaled(): Double = this * value

    fun String.tagged(): String = this + "@" + value
}

fun viaKotlin(m: Meters): String = with(m) { 3.scaled().toString() + "/" + "k".tagged() }
