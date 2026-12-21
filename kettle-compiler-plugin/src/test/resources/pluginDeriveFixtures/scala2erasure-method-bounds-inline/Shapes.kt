package kettle.sample

inline fun <T> inlined(x: T): String where T : Comparable<T>, T : java.io.Serializable = "inl:$x"

fun <T> plain(x: T): String where T : Comparable<T>, T : java.io.Serializable = "plain:$x"

class Holder {
    inline fun <T> inlined(x: T): String where T : Comparable<T>, T : java.io.Serializable = "inl:$x"

    fun <T> plain(x: T): String where T : Comparable<T>, T : java.io.Serializable = "plain:$x"
}

object Picker {
    inline fun <T> inlined(x: T): String where T : Comparable<T>, T : java.io.Serializable = "inl:$x"
}
