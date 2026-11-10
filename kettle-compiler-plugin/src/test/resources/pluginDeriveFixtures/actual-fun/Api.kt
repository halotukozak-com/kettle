package kettle.kmpkinds

expect class Greeter(name: String) {
    val name: String
    fun greet(): String
    companion object {
        fun standard(): Greeter
    }
}

expect fun platformName(): String

expect val CONSTANT: Int

expect interface Formatter {
    fun format(value: Int): String
}

expect annotation class MyAnno()

expect object Registry {
    fun lookup(key: String): String
}
