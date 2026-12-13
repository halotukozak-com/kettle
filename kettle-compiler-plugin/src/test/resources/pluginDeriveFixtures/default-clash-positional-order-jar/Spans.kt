package kettle.consumer.positionaldefaults

fun tag(first: Int = 1, second: Int = 2, block: () -> String): String = "$first/$second/${block()}"

fun triple(a: Int = 1, b: Int = 2, c: Int = 3, block: () -> String): String = "$a$b$c${block()}"

class Range(val from: Int = 0, val to: Int = 10, val label: String) {
    fun shift(start: Int = 100, end: Int = 200, block: () -> String): String = "$start-$end-${block()}"

    fun render(): String = "$from..$to $label"
}
