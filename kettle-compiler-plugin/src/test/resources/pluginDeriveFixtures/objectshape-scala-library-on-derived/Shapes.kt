package kettle.shapefive

interface Greeter {
    fun greet(): String
}

object Solo : Greeter {
    override fun greet(): String = "solo"
}

sealed class Level {
    object Low : Level()

    class High(val n: Int) : Level()
}

object Registry {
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

fun levelName(l: Level): String = when (l) {
    Level.Low -> "low"
    is Level.High -> "high" + l.n
}
