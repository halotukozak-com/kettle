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

fun greet(name: String): String = "hello " + name
