package kettle.sample

@JvmInline
value class Wrapped<out A>(val all: List<A>) : List<A> {
    override val size: Int get() = all.size

    override fun get(index: Int): A = all[index]

    override fun isEmpty(): Boolean = all.isEmpty()

    override fun iterator(): Iterator<A> = all.iterator()

    override fun listIterator(): ListIterator<A> = all.listIterator()

    override fun listIterator(index: Int): ListIterator<A> = all.listIterator(index)

    override fun subList(fromIndex: Int, toIndex: Int): List<A> = all.subList(fromIndex, toIndex)

    override fun lastIndexOf(element: @UnsafeVariance A): Int = all.lastIndexOf(element)

    override fun indexOf(element: @UnsafeVariance A): Int = all.indexOf(element)

    override fun containsAll(elements: Collection<@UnsafeVariance A>): Boolean = all.containsAll(elements)

    override fun contains(element: @UnsafeVariance A): Boolean = all.contains(element)

    fun describe(sep: String): String = all.joinToString(sep)
}
