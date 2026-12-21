package kettle.sample

fun <T> topPick(x: T): String where T : Comparable<T>, T : java.io.Serializable = "top:$x"

fun <T> topReversed(x: T): String where T : java.io.Serializable, T : Comparable<T> = "rev:$x"

fun <T> topArray(xs: Array<T>): T where T : Comparable<T>, T : java.io.Serializable = xs[0]

object Picker {
    fun <T> pick(x: T): String where T : Comparable<T>, T : java.io.Serializable = "obj:$x"
}

class Holder {
    fun <T> pick(x: T): String where T : Comparable<T>, T : java.io.Serializable = "cls:$x"

    fun <T> larger(a: T, b: T): T where T : Comparable<T>, T : java.io.Serializable = if (a > b) a else b
}
