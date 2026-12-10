package kettle.sample

@JvmInline
value class Wrap(val v: Int)

fun Wrap.bump(by: Int): Wrap = Wrap(v + by)

fun combine(a: Wrap, b: Wrap): Int = a.v + b.v

class Tag(val label: String)

fun Tag.withWrap(w: Wrap): String = label + w.v

@JvmInline
value class Outcome<out V, out E> internal constructor(private val raw: Any?) {
    companion object {
        fun <V> ok(value: V): Outcome<V, Nothing> = Outcome(value)
    }

    @Suppress("UNCHECKED_CAST")
    internal fun valueOrNull(): V? = raw as V?
}

fun <V, E, U> Outcome<V, E>.mapValue(transform: (V) -> U): Outcome<U, E> = Outcome(valueOrNull()?.let(transform))

fun <V, E> Outcome<V, E>.valueOr(fallback: (E) -> V): V = requireNotNull(valueOrNull())
