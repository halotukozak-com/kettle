package kettle.sample

class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
    fun above(other: T): Boolean = value.compareTo(other) > 0

    companion object {
        fun <U> larger(a: U, b: U): U where U : Comparable<U>, U : java.io.Serializable = if (a > b) a else b
    }
}

fun <U> smaller(a: U, b: U): U where U : Comparable<U>, U : java.io.Serializable = if (a < b) a else b
