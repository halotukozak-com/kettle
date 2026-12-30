package kettle.sample.twocalls

suspend fun settle(n: Int): Int = n + 1

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    val first = settle(n)
    val second = settle(first)
    return (x is T).toString() + first + second
}
