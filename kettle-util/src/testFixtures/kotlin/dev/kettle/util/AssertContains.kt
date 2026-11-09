package dev.kettle.util

import org.junit.jupiter.api.Assertions

/** Asserts that this collection contains [element]; fails the test with the full collection otherwise. */
infix fun <T> Iterable<T>.shouldContain(element: T) {
    Assertions.assertTrue(element in this, "expected $this to contain $element")
}
