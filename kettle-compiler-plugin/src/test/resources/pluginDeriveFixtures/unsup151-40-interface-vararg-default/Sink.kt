package kettle.sample

interface Sink {
    fun put(vararg xs: String): String = "sink:" + xs.joinToString("+")

    fun drain(): String
}

class ListSink : Sink {
    override fun drain(): String = "drained"
}
