package kettle.core

/**
 * Phase 20 core-surface fixture — a PLAIN Kotlin library, NO Kettle plugin and NO Kettle library dependency.
 * See `Shapes.kt` for the full fixture note.
 *
 * `object Registry` + `class Widget` with a companion object — the locked object/companion rung-3
 * construct.
 */
object Registry {
    val size: Int = 3

    fun greet(): String = "registry"
}

class Widget(val id: Int) {
    companion object {
        fun create(id: Int): Widget = Widget(id)
    }
}
