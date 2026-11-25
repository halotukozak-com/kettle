package kettle.sample

interface Greeter {
    fun greet(): String
}

object Loud : Greeter {
    override fun greet(): String = "LOUD"
}

fun greetViaInterface(g: Greeter): String = g.greet()

fun loudAsGreeter(): Greeter = Loud

class WithCompanion {
    companion object Companion {
        val c: String = "comp"
    }
}

fun readComp(c: WithCompanion.Companion): String = c.c
