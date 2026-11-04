package dev.kettle.util

/**
 * Kettle's synthesized name for an `inner class`'s folded-in outer-instance constructor parameter. The real
 * IR/metadata name of that parameter is a compiler synthetic (`<this>`), never a legal Scala identifier.
 */
const val OUTER_BASE_NAME: String = "outer"

/** The first of [base], `base_`, `base__`, ... that is not in [takenNames]. */
fun freshName(base: String, takenNames: List<String>): String =
    generateSequence(base) { it + "_" }.first { it !in takenNames }
