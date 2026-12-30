package kettle.sample.tailmix

suspend fun settle(n: Int): Int = n + 1

suspend inline fun <reified T> probe(x: Any?, n: Int): Int {
    val settled = settle(n)
    return if (x is T) settle(settled) else -1
}
