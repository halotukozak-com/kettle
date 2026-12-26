package kettle.sample

fun tag(first: Int = 1, second: Int = 2, block: () -> String): String = "tag(" + first + "," + second + "," + block() + ")"

fun joinAll(items: List<String>, separator: String = ", ", prefix: String = "[", postfix: String = "]", transform: (String) -> String): String =
    items.joinToString(separator, prefix, postfix) { transform(it) }

class Printer(private val name: String) {
    fun line(width: Int = 10, indent: Int = 0, text: () -> String): String = name + ":" + width + ":" + indent + ":" + text()
}

fun <T> List<T>.pick(from: Int = 0, until: Int = size, render: (T) -> String): String =
    subList(from, until).joinToString("|") { render(it) }
