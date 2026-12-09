interface Greeter {
    fun greet(): String
}

object Solo : Greeter {
    override fun greet(): String = "solo"
    val count = 3
}

object Hosting {
    class Entry(val id: Int)

    fun make(id: Int): Entry = Entry(id)
}

abstract class Base {
    companion object Factory : Greeter {
        override fun greet(): String = "factory"
    }
}

fun isSolo(a: Any): Boolean = a === Solo

fun greetWith(g: Greeter): String = g.greet()
