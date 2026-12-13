package kettle.sample

class Registry(private val prefix: String) {
    @PublishedApi
    internal val entries: MutableList<String> = mutableListOf()

    fun report(): String = prefix + entries.joinToString(",")

    inline fun <reified T> accepts(value: Any): Boolean = value is T

    inline fun <reified T> register(
        value: Any,
        label: String = "none",
        noinline describe: () -> String,
    ): Registry {
        entries.add("${T::class.simpleName}:${value is T}:$label:${describe()}")
        return this
    }
}

class Holder<E : CharSequence>(private val item: E) {
    @PublishedApi
    internal fun current(): E = item

    inline fun <reified R> itemIs(other: E): String = "${current() is R},${other is R},${current()}$other"
}

data class Tagged(val tag: String) {
    inline fun <reified T> describe(count: Int): String = "$tag:${T::class.simpleName}:$count"
}
