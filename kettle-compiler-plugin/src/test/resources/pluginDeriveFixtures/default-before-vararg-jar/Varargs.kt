package kettle.sample

fun label(head: String, count: Int = 2, vararg tail: String): String = "$head$count${tail.joinToString("")}"

fun total(x: Int, d: Int = 10, vararg rest: Int): Int = x + d + rest.sum()

fun String.wrap(count: Int = 3, vararg tail: String): String = "$this$count${tail.joinToString("")}"

object Labels {
    fun of(head: String, count: Int = 4, vararg tail: String): String = label(head, count, *tail)
}

suspend fun later(head: String, count: Int = 5, vararg tail: String): String = label(head, count, *tail)
