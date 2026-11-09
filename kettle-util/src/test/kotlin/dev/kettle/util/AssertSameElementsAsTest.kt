package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.opentest4j.AssertionFailedError

class AssertSameElementsAsTest {
    @Test
    fun `passes when both collections hold the same elements in a different order`() {
        [1, 2, 3] assertSameElementsAs [3, 1, 2]
    }

    @Test
    fun `distinguishes duplicate counts`() {
        val failure = assertThrows<AssertionFailedError> {
            [1, 1, 2] assertSameElementsAs [1, 2, 2]
        }
        assertTrue("[1, 1, 2]" in failure.message.orEmpty(), failure.message)
        assertTrue("[1, 2, 2]" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun `fails with a readable message on a missing element`() {
        val failure = assertThrows<AssertionFailedError> {
            [1, 2] assertSameElementsAs [1, 2, 3]
        }
        assertTrue("1, 2, 3" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun `passes on two empty collections`() {
        emptyList<String>() assertSameElementsAs emptyList()
    }
}
