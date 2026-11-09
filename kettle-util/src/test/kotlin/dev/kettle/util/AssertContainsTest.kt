package dev.kettle.util

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.opentest4j.AssertionFailedError

class AssertContainsTest {
    @Test
    fun `passes when the element is present`() {
        [1, 2, 3] shouldContain 2
    }

    @Test
    fun `fails with a readable message when the element is absent`() {
        val failure = assertThrows<AssertionFailedError> { [1, 2, 3] shouldContain 4 }
        assertTrue("4" in failure.message.orEmpty(), failure.message)
        assertTrue("[1, 2, 3]" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun `works on a plain Iterable, not just a List`() {
        val seq: Iterable<String> = sequenceOf("a", "b").asIterable()
        seq shouldContain "b"
    }
}
