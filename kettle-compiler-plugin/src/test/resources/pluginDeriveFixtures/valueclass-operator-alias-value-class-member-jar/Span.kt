package kettle.sample

@JvmInline
value class Span<T>(val raw: List<T>) {
    operator fun plus(other: Span<T>): Span<T> = Span(raw + other.raw)
}

fun <T> spanOf(vararg xs: T): Span<T> = Span(xs.toList())
