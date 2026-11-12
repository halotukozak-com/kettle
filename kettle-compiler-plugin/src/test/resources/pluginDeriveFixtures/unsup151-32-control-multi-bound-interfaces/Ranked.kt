package kettle.sample

class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
    fun beats(other: T): Boolean = value.compareTo(other) > 0
}

class UnrelatedControlClass(val n: Int)
