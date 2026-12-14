package kettle.sample

open class Accumulator<Error>(val tag: String) {
    sealed class Value<out A> {
        abstract val value: A
    }

    internal class Error(private val raise: () -> Nothing) : Value<Nothing>() {
        override val value: Nothing get() = raise()
    }

    @PublishedApi
    internal class Ok<out A>(override val value: A) : Value<A>()

    fun <A> ok(a: A): Value<A> = Ok(a)

    fun failing(msg: String): Value<Nothing> = Error { throw IllegalStateException(msg) }

    fun count(): Long = tag.length.toLong()
}
