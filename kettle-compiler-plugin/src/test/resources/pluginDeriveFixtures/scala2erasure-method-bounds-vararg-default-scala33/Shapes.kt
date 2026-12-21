package kettle.sample

class Selector {
    fun <T> best(vararg xs: T): T where T : Comparable<T>, T : java.io.Serializable = xs.max()

    fun <T> withDefault(x: T, label: String = "L"): String where T : Comparable<T>, T : java.io.Serializable = "$label:$x"
}

fun <T> topBest(vararg xs: T): T where T : Comparable<T>, T : java.io.Serializable = xs.max()
