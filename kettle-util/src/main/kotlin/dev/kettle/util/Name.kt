package dev.kettle.util

import java.util.stream.IntStream

/**
 * A non-blank name -- a bare identifier or a dotted/qualified one (`dottedName`, `fullName`). Replaces
 * scattered `require(x.isNotBlank())` guards with a type that cannot hold one.
 */
@JvmInline
value class Name(private val value: String) :
    CharSequence by value,
    Comparable<Name> {
    init {
        require(value.isNotBlank())
    }

    override fun toString(): String = value

    operator fun component1(): String = value

    override fun chars(): IntStream = value.chars()

    override fun codePoints(): IntStream = value.codePoints()

    override fun compareTo(other: Name): Int = value compareTo other.value
}
