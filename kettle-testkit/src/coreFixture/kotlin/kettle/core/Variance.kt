package kettle.core

/**
 * Phase 20 core-surface fixture — a PLAIN Kotlin library, NO Kettle plugin and NO Kettle library dependency.
 * See `Shapes.kt` for the full fixture note.
 *
 * out-variance `Crate<out T>` and in-variance `Sink<in T>` — the two locked rung-3 variance constructs.
 */
class Crate<out T>(val item: T)

class Sink<in T> {
    fun accept(value: T): Int = if (value == null) 0 else 1
}
