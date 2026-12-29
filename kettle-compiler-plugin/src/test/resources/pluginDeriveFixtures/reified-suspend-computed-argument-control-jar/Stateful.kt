package kettle.sample.computed

suspend fun settle(n: Int): Int = n + 1

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    val settled = settle(n.toString().length)
    return (x is T).toString() + settled
}
