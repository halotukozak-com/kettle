package kettle.sample

class Option<out A>(val orNull: A?) {
    val isDefined: Boolean get() = orNull != null

    override fun toString(): String = if (orNull == null) "None" else "Some($orNull)"
}

inline fun <A, B> Option<A>.flatMap(f: (A) -> Option<B>): Option<B> =
    if (orNull == null) Option(null) else f(orNull as A)

inline fun <reified B> Option<*>.filterIsInstance(): Option<B> =
    flatMap { value ->
        when (value) {
            is B -> Option(value)
            else -> Option(null)
        }
    }

@Suppress("UNCHECKED_CAST")
inline fun <K, reified R> Map<K, Any?>.filterIsInstance(): Map<K, R> =
    filterValues { it is R } as Map<K, R>

fun greet(name: String): String = "hello " + name
