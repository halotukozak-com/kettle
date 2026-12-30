package kettle.sample.castbound

suspend fun fetch(): Any? = null

suspend inline fun <reified T : Number> probe(label: String): String {
    val first = fetch() as T
    val second = fetch() as T
    return label + ":" + first + ":" + second
}
