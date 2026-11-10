package kettle.sample

fun greet(name: String): String = "hi $name"

fun Int.doubled(): Int = this * 2

fun String.joinWith(other: String, sep: String): String = this + sep + other

object Solo {
    fun hi(): String = "solo"
}
