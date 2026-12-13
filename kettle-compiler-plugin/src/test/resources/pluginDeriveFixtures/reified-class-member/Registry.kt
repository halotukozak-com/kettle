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
