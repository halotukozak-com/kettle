package kettle.sample

fun `join all`(vararg parts: String): String = parts.joinToString("+")

fun `sum all`(vararg xs: Int): Int = xs.sum()

class Joiner(val tag: String) {
    fun `tag all`(vararg parts: String): String = tag + parts.joinToString(",")
}
