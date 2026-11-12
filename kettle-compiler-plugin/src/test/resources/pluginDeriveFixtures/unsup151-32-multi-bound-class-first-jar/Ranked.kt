package kettle.sample

open class Base(val rank: Int)

interface Rivals<T> {
    fun beats(other: T): Boolean
}

class Item(rank: Int) : Base(rank), Rivals<Item> {
    override fun beats(other: Item): Boolean = rank > other.rank
}

class Ranked<T>(val value: T) where T : Base, T : Rivals<T> {
    fun wins(other: T): Boolean = value.beats(other)
    fun rankOf(): Int = value.rank
}
