package kettle.sample

data class Box<T>(val value: T)

sealed interface Node {
    data class Leaf(val name: String) : Node

    data class Branch(val left: Node, val right: Node) : Node
}

enum class Color { RED, GREEN }

fun <T> describe(x: T): String where T : Comparable<T>, T : java.io.Serializable = "d:$x"
