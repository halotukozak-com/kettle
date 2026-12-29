package kettle.sample

abstract class Handler {
    abstract val transform: (Int) -> Any
    open fun make(): () -> Any = { 10 }
    fun run(n: Int): String = transform(n).toString() + "/" + make()().toString()
}

class DoubleHandler : Handler() {
    override val transform: (Int) -> Any = { it * 2 }
}

fun provider(): () -> Any = { "provided" }

fun numberProvider(): () -> Any = { 99 }
