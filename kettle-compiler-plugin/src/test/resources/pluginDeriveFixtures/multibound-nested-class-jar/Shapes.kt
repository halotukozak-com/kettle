package kettle.sample

class Outer {
    class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
        fun held(): T = value
    }
}
