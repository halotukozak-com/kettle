package kettle.sample

class Cell<A> internal constructor(private val content: A) {
    fun peek(): A = content

    companion object {
        fun <A> of(a: A): Cell<A> = Cell(a)
    }
}
