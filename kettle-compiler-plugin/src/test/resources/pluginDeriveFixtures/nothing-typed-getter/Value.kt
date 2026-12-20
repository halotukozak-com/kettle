package kettle.sample

class Holder<T> {
    sealed class Value<out A> {
        abstract val value: A
    }

    internal class Failed(private val message: String) : Value<Nothing>() {
        override val value: Nothing get() = throw IllegalStateException(message)
    }

    fun failing(message: String): Value<Nothing> = Failed(message)
}
