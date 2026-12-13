package kettle.sample

class Box<T>(val name: String?, val relaxed: Boolean, val extra: Int, val value: String)

inline fun <reified T : Any> make(
    name: String? = null,
    relaxed: Boolean = false,
    vararg more: String,
    block: Box<T>.() -> Unit = {},
): Box<T> = Box<T>(name, relaxed, more.size, T::class.java.simpleName).apply(block)
