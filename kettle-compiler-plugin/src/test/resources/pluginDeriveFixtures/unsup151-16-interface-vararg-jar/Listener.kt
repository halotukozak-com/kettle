package kettle.sample

interface Listener {
    fun listen(vararg tags: String): String
    fun lead(vararg tags: String, level: Int): String
}

fun fire(listener: Listener): String = listener.listen("a", "b") + "/" + listener.lead("c", level = 2)
