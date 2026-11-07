package kettle.core

/**
 * Core-surface fixture — a PLAIN Kotlin library, NO Kettle plugin and NO Kettle library dependency.
 * See `Shapes.kt` for the full fixture note.
 *
 * out-variance `Crate<out T>` and in-variance `Sink<in T>` — the two locked rung-3 variance constructs.
 */
class Crate<out T>(val item: T)

class Sink<in T> {
    fun accept(value: T): Int = if (value == null) 0 else 1
}

class Shelf<T>(val item: T)

class Labelled<out T : CharSequence>(val label: T)

/** Star-projected use sites, one per declaration-site variance shape. */
class StarProbe {
    fun crate(c: Crate<*>): Int = 1

    fun sink(s: Sink<*>): Int = 2

    fun shelf(s: Shelf<*>): Int = 3

    fun labelled(l: Labelled<*>): Int = 4

    fun list(xs: List<*>): Int = 5
}
