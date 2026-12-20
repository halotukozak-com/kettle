package kettle.sample

interface Labelled {
    fun label(): String
}

open class Holder<T>(val value: T) : Labelled where T : Comparable<T>, T : java.io.Serializable {
    val twice: String by lazy { "$value$value" }

    protected open fun hidden(): String = "h"

    fun reveal(): String = hidden() + label()

    override fun label(): String = "L"

    fun above(other: T): Boolean = value.compareTo(other) > 0
}
