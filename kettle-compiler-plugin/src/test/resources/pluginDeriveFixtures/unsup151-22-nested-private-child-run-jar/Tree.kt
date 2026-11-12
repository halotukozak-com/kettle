package kettle.sample

sealed class Tree {
    class Leaf(val value: Int) : Tree()
    private class Hidden : Tree()

    companion object {
        fun leaf(): Tree = Leaf(1)
        fun hidden(): Tree = Hidden()
    }
}
