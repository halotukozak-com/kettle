package kettle.sample

class Ranked<T>(val values: Array<T>) where T : Comparable<T>, T : java.io.Serializable {
    fun first(): T = values[0]
}
