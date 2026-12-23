package kettle.sample

open class Stmt<out T>(val label: String)

interface Executable<out T, S : Stmt<T>> {
    val statement: S

    fun describe(): String = statement.label
}

class Select : Executable<String, Stmt<String>> {
    override val statement: Stmt<String> = Stmt("select")
}
