package kettle.nestedcomp

class Widget {
    companion object {
        class Row(val n: Int) {
            fun twice(): Int = n * 2
        }

        enum class Kind { Small, Large }

        fun make(n: Int): Row = Row(n)
    }
}

class Outer {
    class Inner {
        companion object {
            class Leaf(val s: String)

            fun leaf(s: String): Leaf = Leaf(s)
        }
    }
}

enum class Mode {
    A, B;

    class Tag(val label: String)

    companion object {
        fun tag(label: String): Tag = Tag(label)
    }
}
