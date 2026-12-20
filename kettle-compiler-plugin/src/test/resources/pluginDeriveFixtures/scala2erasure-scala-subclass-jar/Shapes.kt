package kettle.sample

open class Base<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
    open fun describe(other: T): String = if (value.compareTo(other) > 0) "gt" else "le"

    protected fun secret(): String = "s"

    open fun sameAs(other: T): Boolean = value == other
}
