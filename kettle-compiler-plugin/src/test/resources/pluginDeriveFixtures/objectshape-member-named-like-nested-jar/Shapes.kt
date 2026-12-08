package kettle.shapeone

object Registry {
    data class Name(val v: Int)

    object Marker {
        fun tag(): String = "marker"
    }

    fun Name(s: String): String = "fun:$s"

    fun Marker(): String = "fun-marker"
}

fun describe(n: Registry.Name): String = "name:" + n.v
