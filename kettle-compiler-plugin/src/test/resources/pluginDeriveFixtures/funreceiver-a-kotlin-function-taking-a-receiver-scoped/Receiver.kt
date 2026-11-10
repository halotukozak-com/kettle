package kettle.sample

class Builder {
    var text: String = ""
    fun append(s: String) { text += s }
}

fun build(block: Builder.() -> Unit): String {
    val b = Builder()
    b.block()
    return b.text
}

fun applyReceiver(x: Int, block: Int.(Int) -> Int): Int = x.block(10)
