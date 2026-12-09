package kettle.shapesix

open class Json(val pretty: Boolean = false) {
    fun render(v: Int): String = if (pretty) "pretty:$v" else "plain:$v"

    companion object Default : Json()
}

fun isDefault(j: Any): Boolean = j === Json.Default

fun renderWith(j: Json): String = j.render(1)
