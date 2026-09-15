package kettle.sample

/** Probe shapes for metadata audits. Never given a `.tasty` by the spike. */
data class Pair2(val a: Int, val b: String)

enum class Color {
    RED,
    GREEN {
        override fun label(): String = "green!"
    },
    ;

    open fun label(): String = name.lowercase()
}

typealias Name = String

class Out<out T>(val item: T)

fun describe(name: Name, n: Int?): String = "$name/$n"
