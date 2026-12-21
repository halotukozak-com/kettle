package kettle.sample

interface Sorter {
    fun <T> sorted(xs: List<T>): List<T> where T : Comparable<T>, T : java.io.Serializable
}

class AscendingSorter : Sorter {
    override fun <T> sorted(xs: List<T>): List<T> where T : Comparable<T>, T : java.io.Serializable = xs.sorted()
}
