package kettle.sample

inline fun <R> inlineRun(f: () -> R): R = f()

inline fun <reified T> label(x: Any?, n: Int): String = inlineRun {
    if (x is T) {
        when (n) {
            1 -> "one"
            2 -> "two"
            3 -> "three"
            else -> "many"
        }
    } else {
        "no"
    }
}

fun greet(name: String): String = "hello " + name

fun kotlinDirect(): String =
    listOf(label<String>("x", 1), label<String>("x", 3), label<String>("x", 9), label<Int>("x", 2)).joinToString(",")
