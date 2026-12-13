package kettle.sample

class Body {
    private val parts = mutableListOf<String>()

    fun text(value: String) {
        parts += value
    }

    fun render(): String = parts.joinToString(",")
}

fun body(classes: String, block: Body.() -> Unit): String = classes + ":" + Body().apply(block).render()

fun two(prefix: String, count: Int, block: Body.() -> Unit): String =
    prefix + count + ":" + Body().apply(block).render()

object Tags {
    fun tag(name: String, block: Body.() -> Unit): String = "<" + name + ">" + Body().apply(block).render()
}
