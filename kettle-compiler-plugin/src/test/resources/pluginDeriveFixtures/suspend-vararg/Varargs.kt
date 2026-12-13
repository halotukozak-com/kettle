package kettle.sample

suspend fun sum(x: Int, vararg rest: Int): Int = x + rest.sum()

suspend fun String.joined(vararg parts: String): String = this + parts.joinToString("")

object Totals {
    suspend fun count(vararg items: String): Int = items.size
}

class Adder {
    suspend fun add(x: Int, vararg rest: Int): Int = x + rest.sum()
}
