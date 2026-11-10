package kettle.kmpkinds

actual class Greeter actual constructor(actual val name: String) {
    actual fun greet(): String = "hello " + name
    actual companion object {
        actual fun standard(): Greeter = Greeter("world")
    }
}

actual fun platformName(): String = "jvm"

actual val CONSTANT: Int = 42

actual interface Formatter {
    actual fun format(value: Int): String
}

actual annotation class MyAnno actual constructor()

actual object Registry {
    actual fun lookup(key: String): String = "jvm:" + key
}

fun render(f: Formatter, v: Int): String = "[" + f.format(v) + "]"

@MyAnno
class Tagged

class Untagged
