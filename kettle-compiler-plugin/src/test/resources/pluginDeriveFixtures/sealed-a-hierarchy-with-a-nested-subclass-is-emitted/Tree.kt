package kettle.sample

sealed class Tree {
    private data class Leaf(val value: Int) : Tree()
}
