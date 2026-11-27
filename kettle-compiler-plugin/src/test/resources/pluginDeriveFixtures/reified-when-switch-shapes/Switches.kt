package kettle.sample

interface Labeler {
    fun label(value: Any?, n: Int): String
}

inline fun <R> inlineRun(f: () -> R): R = f()

inline fun <reified T> sparse(x: Any?, n: Int): String = inlineRun {
    if (x is T) {
        when (n) {
            1 -> "one"
            100 -> "hundred"
            10000 -> "ten thousand"
            else -> "other"
        }
    } else {
        "no"
    }
}

inline fun <reified T> word(x: Any?, s: String): Int = inlineRun {
    if (x is T) {
        when (s) {
            "a" -> 1
            "b", "c" -> 2
            "d" -> 3
            else -> 0
        }
    } else {
        -1
    }
}

inline fun <reified T> labeler(): Labeler = object : Labeler {
    override fun label(value: Any?, n: Int): String = if (value is T) {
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

fun kotlinDirect(): String = listOf(
    sparse<String>("x", 100),
    sparse<String>("x", 7),
    sparse<Int>("x", 1),
    word<String>("x", "c").toString(),
    word<String>("x", "z").toString(),
    word<Int>("x", "a").toString(),
    labeler<String>().label("x", 3),
    labeler<String>().label("x", 9),
    labeler<Int>().label("x", 1),
).joinToString(",")
