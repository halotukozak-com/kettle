package kettle.sample

suspend fun fetch(url: String, retries: Int = 3, timeout: Long = 100L): String = "$url|$retries|$timeout"

suspend fun <A> both(first: A, second: A, sep: String = ",", wrap: Boolean = false): String {
    val joined = "$first$sep$second"
    return if (wrap) "[$joined]" else joined
}
