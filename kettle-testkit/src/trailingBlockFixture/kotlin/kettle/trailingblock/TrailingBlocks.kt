package kettle.trailingblock

class Builder {
    private val parts = mutableListOf<String>()

    fun add(part: String) {
        parts += part
    }

    fun render(): String = parts.joinToString(",")
}

fun build(
    prefix: String? = null,
    count: Int = 1,
    block: Builder.() -> Unit = {}
): String {
    val builder = Builder()
    builder.block()
    return "${prefix ?: "-"}:$count:${builder.render()}"
}

fun Builder.section(title: String? = null, block: Builder.() -> Unit = {}): Builder {
    add(title ?: "untitled")
    block()
    return this
}

fun describeRun(label: String, block: () -> String = { "none" }): String = "$label=${block()}"
