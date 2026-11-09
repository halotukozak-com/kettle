package dev.kettle.util

import org.junit.jupiter.api.Assertions

/**
 * Asserts that this value is a [T] (or a subtype of it) and returns it narrowed; fails the test with the
 * actual runtime type otherwise. Mirrors [assertThrows]'s reified-receiver shape.
 */
inline fun <reified T> Any?.assertIs(): T {
    Assertions.assertTrue(
        this is T,
        "expected an instance of ${T::class.qualifiedName} but got " +
            (this?.let { it::class.qualifiedName } ?: "null") + ": $this",
    )
    @Suppress("UNCHECKED_CAST")
    return this as T
}
