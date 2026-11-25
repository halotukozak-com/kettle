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

inline fun <reified T> kindOf(x: Any?, y: Any?): String = inlineRun {
    if (x is T) {
        when (y) {
            is String -> "string"
            is Int -> "int"
            is Long -> "long"
            else -> "unknown"
        }
    } else {
        "other"
    }
}

fun greet(name: String): String = "hello " + name
