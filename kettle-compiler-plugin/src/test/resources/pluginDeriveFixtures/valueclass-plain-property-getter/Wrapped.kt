package kettle.sample

@JvmInline
value class Wrapped(val all: List<String>) {
    val size: Int get() = all.size

    val firstOrEmpty: String get() = all.firstOrNull() ?: ""

    fun describe(sep: String): String = all.joinToString(sep)
}
