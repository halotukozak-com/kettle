package kettle.sample

class Ranked<T>(val value: T, val label: String = "r") where T : Comparable<T>, T : java.io.Serializable {
    fun joined(sep: String, vararg more: String): String = label + sep + more.joinToString(sep)

    fun prefixed(prefix: String = "p"): String = prefix + label

    fun above(other: T): Boolean = value.compareTo(other) > 0

    fun copies(n: Int): Array<Any?> = Array(n) { value }

    companion object {
        fun of(text: String): Ranked<String> = Ranked(text)

        const val DEFAULT_LABEL: String = "r"
    }
}
