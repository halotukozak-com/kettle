package dev.kettle.util

import org.junit.jupiter.api.Assertions

/**
 * Asserts that this collection and [expected] hold the same elements with the same multiplicity, in any
 * order (two `[1, 1, 2]` collections are equal to each other but not to `[1, 2, 2]`). Fails the test with
 * both collections' full contents otherwise.
 */
infix fun <T> Iterable<T>.assertSameElementsAs(expected: Iterable<T>) {
    val actualCounts = this.groupingBy { it }.eachCount()
    val expectedCounts = expected.groupingBy { it }.eachCount()
    Assertions.assertEquals(expectedCounts, actualCounts) {
        "expected the same elements (any order, duplicates counted) as $expected but got $this"
    }
}
