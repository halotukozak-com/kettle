package kettle.sample

class Holder {
    fun <T> pickBigger(a: T, b: T): T where T : Comparable<T>, T : java.io.Serializable = if (a >= b) a else b
}

fun otherControlFunction(): Int = 1
