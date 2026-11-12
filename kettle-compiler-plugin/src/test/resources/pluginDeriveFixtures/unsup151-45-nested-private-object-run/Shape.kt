package kettle.sample

sealed class Tree {
    class Leaf(val value: Int) : Tree()
    private object Empty : Tree()

    companion object {
        fun leaf(): Tree = Leaf(1)
        fun empty(): Tree = Empty
    }
}
