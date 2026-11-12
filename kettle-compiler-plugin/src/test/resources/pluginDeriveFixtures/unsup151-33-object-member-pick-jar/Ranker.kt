package kettle.sample

object Ranker {
    fun <T> pickSmaller(a: T, b: T): T where T : Comparable<T>, T : java.io.Serializable = if (a <= b) a else b
}
