package halotukozak.kettle.util

/**
 * Kettle's synthesized name for an `inner class`'s folded-in outer-instance constructor parameter. The real
 * IR/metadata name of that parameter is a compiler synthetic (`<this>`), never a legal Scala identifier.
 */
public val OUTER_BASE_NAME: NonEmptyString = NES("outer")

/** The first of [base], `base_`, `base__`, ... that is not in [takenNames]. */
public fun freshName(base: NonEmptyString, takenNames: List<NonEmptyString>): NonEmptyString =
    generateSequence(base) { it + "_" }.first { it !in takenNames }
