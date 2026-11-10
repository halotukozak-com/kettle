package kettle.sample

class Sorter<T : Comparable<T>>(val value: T) {
    fun pick(other: T): Int = value.compareTo(other)
}

class Ranked<T>(val value: T) where T : Comparable<T>, T : java.io.Serializable {
    fun beats(other: T): Boolean = value.compareTo(other) > 0
}

class Plain(val n: Int)

interface Named
interface Aged

class PlainMultiBound<T>(val value: T) where T : Named, T : Aged

object MaxOf {
    fun <T : Comparable<T>> maxOf(a: T, b: T): T = if (a >= b) a else b
}

open class Builder<T : Builder<T>>(val count: Int) {
    fun total(other: T): Int = count + other.count
}

class Counter(count: Int) : Builder<Counter>(count)

class Labeled<T : Comparable<String>>(val value: T) {
    fun rank(other: String): Int = value.compareTo(other)
}
