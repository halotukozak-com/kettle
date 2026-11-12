package coll5

data class P(val x: Int) {
    companion object {
        fun copy(p: P): P = p
        fun apply(x: Int): P = P(x + 1)
    }
}
