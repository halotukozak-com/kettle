package kettle.sample

interface Aged<T> {
    fun olderThan(other: T): Boolean
}

interface Named

class Item(val age: Int) : Aged<Item>, Named {
    override fun olderThan(other: Item): Boolean = age > other.age
}

class Ranked<T>(val value: T) where T : Aged<T>, T : Named {
    fun beats(other: T): Boolean = value.olderThan(other)
    fun held(): T = value
}
