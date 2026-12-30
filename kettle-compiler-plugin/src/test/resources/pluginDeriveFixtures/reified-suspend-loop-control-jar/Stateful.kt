package kettle.sample.loopy

suspend fun settle(n: Int): Int = n + 1

suspend inline fun <reified T> probe(x: Any?, n: Int): String {
    var total = 0
    for (i in 0 until n) {
        val settled = settle(i)
        total += settled
    }
    return (x is T).toString() + total
}
