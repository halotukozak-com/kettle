package kettle.sample

class Html

class Body {
    private val parts = mutableListOf<String>()

    fun text(value: String) {
        parts += value
    }

    fun render(): String = parts.joinToString(",")
}

fun Html.body(classes: String, block: Body.() -> Unit): String = classes + ":" + Body().apply(block).render()
