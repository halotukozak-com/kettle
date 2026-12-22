package kettle.sample

data class Cells<A> internal constructor(val items: List<A>) {
    companion object {
        suspend fun <A> new(size: Int, f: (Int) -> A): Cells<A> = Cells(List(size, f))

        suspend fun <A> new(size: Int, a: A): Cells<A> = new(size) { a }

        suspend fun <A> new(vararg items: A): Cells<A> = Cells(items.toList())

        suspend fun <A> new(items: Iterable<A>): Cells<A> = Cells(items.toList())

        suspend fun <A> empty(): Cells<A> = Cells(emptyList())

        fun tryOf(value: Int): Result<Int> = Result.success(value)
    }
}

enum class Shade {
    LIGHT,
    DARK;

    companion object {
        suspend fun pick(dark: Boolean): Shade = if (dark) DARK else LIGHT

        fun tryPick(dark: Boolean): Result<Shade> = Result.success(if (dark) DARK else LIGHT)
    }
}
