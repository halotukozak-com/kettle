package kettle.sample

interface GBase<T> {
    fun of(): T
}

interface GMid<T> : GBase<T>

class IntLeaf(private val n: Int) : GMid<Int> {
    override fun of(): Int = n
}
