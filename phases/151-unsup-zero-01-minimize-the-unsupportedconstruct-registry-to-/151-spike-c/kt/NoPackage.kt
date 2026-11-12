class Plain(val n: Int) {
    fun twice(): Int = n * 2
}

fun greet(name: String): String = "hi $name"

object Reg {
    fun id(): Int = 7
}
