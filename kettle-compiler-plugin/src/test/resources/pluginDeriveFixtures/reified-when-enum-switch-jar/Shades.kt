package kettle.sample

enum class Color { RED, GREEN, BLUE }

inline fun <R> inlineRun(f: () -> R): R = f()

inline fun <reified T> shade(x: Any?, c: Color): String = inlineRun {
    if (x is T) {
        when (c) {
            Color.RED -> "warm"
            Color.GREEN -> "fresh"
            Color.BLUE -> "cold"
        }
    } else {
        "no"
    }
}

interface Painter {
    fun paint(x: Any?, c: Color): String
}

inline fun <reified T> painter(): Painter = object : Painter {
    override fun paint(x: Any?, c: Color): String = if (x is T) {
        when (c) {
            Color.RED -> "red"
            Color.GREEN -> "green"
            Color.BLUE -> "blue"
        }
    } else {
        "none"
    }
}

fun kotlinDirect(): String = listOf(
    shade<String>("x", Color.RED),
    shade<String>("x", Color.GREEN),
    shade<String>("x", Color.BLUE),
    shade<String>(1, Color.RED),
    painter<String>().paint("x", Color.RED),
    painter<String>().paint("x", Color.BLUE),
    painter<String>().paint(1, Color.GREEN),
).joinToString(",")
