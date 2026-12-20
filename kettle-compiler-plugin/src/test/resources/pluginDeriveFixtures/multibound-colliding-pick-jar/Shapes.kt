package kettle.sample

class Picker<T> where T : Comparable<T>, T : java.io.Serializable {
    fun pick(x: T): String = "t"

    fun pick(x: java.io.Serializable): String = "s"
}
