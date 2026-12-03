package kettle.sample

inline fun <R> inlineRun(f: () -> R): R = f()

inline fun <reified T> sizeOf(x: Any?, n: Int): String = inlineRun {
    if (x is T) {
        when {
            n < 0 -> "negative"
            n == 0 -> "zero"
            n < 10 -> "small"
            else -> "large"
        }
    } else {
        "other"
    }
}

fun greet(name: String): String = "hello " + name
