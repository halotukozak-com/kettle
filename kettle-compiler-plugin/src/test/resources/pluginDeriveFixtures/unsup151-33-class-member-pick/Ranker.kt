package kettle.sample

open class Ranker {
    open fun <T> pickSmaller(a: T, b: T): T where T : Comparable<T>, T : java.io.Serializable = if (a <= b) a else b
}

class ReverseRanker : Ranker() {
    override fun <T> pickSmaller(a: T, b: T): T where T : Comparable<T>, T : java.io.Serializable = if (a >= b) a else b
}
