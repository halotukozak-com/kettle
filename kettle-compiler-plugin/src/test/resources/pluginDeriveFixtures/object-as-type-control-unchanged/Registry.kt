package kettle.sample

object Registry {
    val label: String = "registry"
}

class Plain(val n: Int)

enum class Color { RED, GREEN }

interface Greeter {
    fun greet(): String
}

object Loud : Greeter {
    override fun greet(): String = "LOUD"
}

fun describePlain(p: Plain): Int = p.n

fun colorName(c: Color): String = c.name

fun labelOf(): String = Registry.label

fun greetViaInterface(g: Greeter): String = g.greet()

fun loudAsGreeter(): Greeter = Loud
